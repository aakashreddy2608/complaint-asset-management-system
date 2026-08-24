package com.example.demo.service;

import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.InternalNoteRequest;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.ResolveTicketRequest;
import com.example.demo.dto.SupervisorStatisticsResponse;
import com.example.demo.dto.SupervisorTicketDetailsResponse;
import com.example.demo.dto.TechnicianTicketSummaryResponse;
import com.example.demo.dto.ChangeStatusRequest;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketStateException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Asset;
import com.example.demo.model.Comment;
import com.example.demo.model.Ticket;
import com.example.demo.model.TicketHistory;
import com.example.demo.model.User;
import com.example.demo.model.enums.NotificationType;
import com.example.demo.model.enums.Role;
import com.example.demo.model.enums.SlaStatus;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.repository.AssetRepository;
import com.example.demo.repository.CommentRepository;
import com.example.demo.repository.TicketHistoryRepository;
import com.example.demo.repository.TicketRepository;
import com.example.demo.repository.UserRepository;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Technician-side ticket management: scoped strictly to tickets assigned to the authenticated
 * technician. Mirrors {@link SupervisorTicketService}'s structure (department scope there,
 * assignedTechnicianId scope here) and reuses the same shared DTOs/repositories/NotificationService/
 * SlaService rather than duplicating them - only the ownership predicate and the allowed status
 * transitions differ, since a technician's action set is intentionally narrower than a supervisor's
 * (no assign/priority/category changes, no CANCELLED/REJECTED, no direct CLOSED/REOPENED).
 */
@Service
public class TechnicianTicketService {

    private static final Logger log = LoggerFactory.getLogger(TechnicianTicketService.class);
    private static final Pattern TICKET_ID_PATTERN = Pattern.compile("^HD-\\d{4}-\\d{6}$");

    // Technician's status changes are deliberately narrower than a supervisor's: only the
    // "actively working the ticket" loop. RESOLVED goes through resolveTicket() (needs resolution
    // details); CLOSED/REOPENED belong to the user-confirmation workflow; CANCELLED/REJECTED are
    // supervisor-only triage decisions, not something a technician should be able to trigger.
    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED_STATUS_TRANSITIONS = new EnumMap<>(TicketStatus.class);
    static {
        ALLOWED_STATUS_TRANSITIONS.put(TicketStatus.ASSIGNED, EnumSet.of(TicketStatus.IN_PROGRESS));
        ALLOWED_STATUS_TRANSITIONS.put(TicketStatus.IN_PROGRESS, EnumSet.of(TicketStatus.WAITING_FOR_USER));
        ALLOWED_STATUS_TRANSITIONS.put(TicketStatus.WAITING_FOR_USER, EnumSet.of(TicketStatus.IN_PROGRESS));
    }

    private static final Set<TicketStatus> RESOLVABLE_FROM = EnumSet.of(
            TicketStatus.IN_PROGRESS, TicketStatus.WAITING_FOR_USER, TicketStatus.REOPENED);

    private static final int MAX_NOTE_LENGTH = 2000;
    private static final int MAX_RESOLUTION_DETAILS_LENGTH = 4000;

    private final TicketRepository ticketRepository;
    private final TicketHistoryRepository ticketHistoryRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final AssetRepository assetRepository;
    private final MongoTemplate mongoTemplate;
    private final SlaService slaService;
    private final NotificationService notificationService;

    public TechnicianTicketService(TicketRepository ticketRepository,
                                    TicketHistoryRepository ticketHistoryRepository,
                                    CommentRepository commentRepository,
                                    UserRepository userRepository,
                                    AssetRepository assetRepository,
                                    MongoTemplate mongoTemplate,
                                    SlaService slaService,
                                    NotificationService notificationService) {
        this.ticketRepository = ticketRepository;
        this.ticketHistoryRepository = ticketHistoryRepository;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.assetRepository = assetRepository;
        this.mongoTemplate = mongoTemplate;
        this.slaService = slaService;
        this.notificationService = notificationService;
    }

    /**
     * Ticket counts scoped to the authenticated technician's own assignments only - never a
     * system-wide or another technician's count. SLA at-risk/breached is computed live over the
     * technician's own currently-open caseload, the same pattern SupervisorTicketService uses for
     * its department-scoped dashboard.
     */
    public SupervisorStatisticsResponse getMyStatistics(String authenticatedUsername) {
        User technician = requireTechnician(authenticatedUsername);

        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("assignedTechnicianId").is(technician.getId())),
                Aggregation.group("status").count().as("count")
        );
        AggregationResults<Document> results = mongoTemplate.aggregate(aggregation, "tickets", Document.class);

        Map<String, Long> countsByStatus = new HashMap<>();
        for (Document doc : results.getMappedResults()) {
            countsByStatus.put(doc.getString("_id"), ((Number) doc.get("count")).longValue());
        }

        long total = countsByStatus.values().stream().mapToLong(value -> value.longValue()).sum();
        long newCount = countsByStatus.getOrDefault(TicketStatus.NEW.name(), 0L);
        long assigned = countsByStatus.getOrDefault(TicketStatus.ASSIGNED.name(), 0L);
        long inProgress = countsByStatus.getOrDefault(TicketStatus.IN_PROGRESS.name(), 0L);
        long waitingForUser = countsByStatus.getOrDefault(TicketStatus.WAITING_FOR_USER.name(), 0L);
        long resolved = countsByStatus.getOrDefault(TicketStatus.RESOLVED.name(), 0L);
        long closed = countsByStatus.getOrDefault(TicketStatus.CLOSED.name(), 0L);
        long reopened = countsByStatus.getOrDefault(TicketStatus.REOPENED.name(), 0L);

        List<Ticket> openTickets = ticketRepository.findByAssignedTechnicianId(technician.getId()).stream()
                .filter(t -> SlaService.OPEN_STATUSES.contains(t.getStatus()))
                .collect(Collectors.toList());
        Instant now = Instant.now();
        long slaAtRisk = 0;
        long slaBreached = 0;
        for (Ticket ticket : openTickets) {
            SlaStatus computed = slaService.calculateStatus(ticket, now);
            if (computed == SlaStatus.AT_RISK) {
                slaAtRisk++;
            } else if (computed == SlaStatus.BREACHED) {
                slaBreached++;
            }
        }

        return new SupervisorStatisticsResponse(total, newCount, assigned, inProgress, waitingForUser,
                resolved, closed, reopened, slaAtRisk, slaBreached);
    }

    /**
     * Paginated, technician-scoped ticket list with optional search filters (ticket ID/title
     * substring, status, priority) - every filter is AND'd with a mandatory assignedTechnicianId
     * equality clause built server-side from the authenticated caller, so no combination of filter
     * values can surface another technician's ticket. Filtered and paged at the database level
     * (mirrors AdminTicketService's search query-building pattern), never findAll()-then-filter.
     */
    public PagedResponse<TechnicianTicketSummaryResponse> searchMyTickets(String authenticatedUsername,
                                                                            String ticketIdQuery, String titleQuery,
                                                                            TicketStatus status, TicketPriority priority,
                                                                            Pageable pageable) {
        User technician = requireTechnician(authenticatedUsername);

        List<Criteria> clauses = new ArrayList<>();
        clauses.add(Criteria.where("assignedTechnicianId").is(technician.getId()));
        if (StringUtils.hasText(ticketIdQuery)) {
            clauses.add(Criteria.where("ticketId").regex(Pattern.quote(ticketIdQuery.trim()), "i"));
        }
        if (StringUtils.hasText(titleQuery)) {
            clauses.add(Criteria.where("title").regex(Pattern.quote(titleQuery.trim()), "i"));
        }
        if (status != null) {
            clauses.add(Criteria.where("status").is(status));
        }
        if (priority != null) {
            clauses.add(Criteria.where("priority").is(priority));
        }

        Query query = new Query().addCriteria(new Criteria().andOperator(clauses.toArray(new Criteria[0])));
        long total = mongoTemplate.count(query, Ticket.class);

        Query pageQuery = Query.of(query).with(pageable);
        List<Ticket> tickets = mongoTemplate.find(pageQuery, Ticket.class);

        List<TechnicianTicketSummaryResponse> content = tickets.stream()
                .map(this::refreshAndSummarize)
                .collect(Collectors.toList());

        int totalPages = pageable.getPageSize() == 0 ? 1 : (int) Math.ceil((double) total / pageable.getPageSize());
        return new PagedResponse<>(content, pageable.getPageNumber(), pageable.getPageSize(), total, totalPages);
    }

    public SupervisorTicketDetailsResponse getTicketDetails(String ticketId, String authenticatedUsername) {
        User technician = requireTechnician(authenticatedUsername);
        Ticket ticket = requireOwnedTicket(ticketId, technician);
        refreshAndPersistSla(ticket);
        return toDetails(ticket);
    }

    public List<TicketHistoryEntryResponse> getTicketHistory(String ticketId, String authenticatedUsername) {
        User technician = requireTechnician(authenticatedUsername);
        Ticket ticket = requireOwnedTicket(ticketId, technician);
        return ticketHistoryRepository.findByTicketIdOrderByTimestampAsc(ticket.getTicketId()).stream()
                .map(this::toHistoryEntry)
                .collect(Collectors.toList());
    }

    public List<CommentResponse> getPublicComments(String ticketId, String authenticatedUsername) {
        User technician = requireTechnician(authenticatedUsername);
        Ticket ticket = requireOwnedTicket(ticketId, technician);
        return commentRepository.findByTicketIdAndInternalOrderByCreatedAtAsc(ticket.getTicketId(), false).stream()
                .map(this::toCommentResponse)
                .collect(Collectors.toList());
    }

    public List<CommentResponse> getInternalNotes(String ticketId, String authenticatedUsername) {
        User technician = requireTechnician(authenticatedUsername);
        Ticket ticket = requireOwnedTicket(ticketId, technician);
        return commentRepository.findByTicketIdAndInternalOrderByCreatedAtAsc(ticket.getTicketId(), true).stream()
                .map(this::toCommentResponse)
                .collect(Collectors.toList());
    }

    public CommentResponse addInternalNote(String ticketId, String authenticatedUsername, InternalNoteRequest request) {
        if (request == null || !StringUtils.hasText(request.getMessage())) {
            throw new TicketValidationException("Note message must not be blank");
        }
        if (request.getMessage().length() > MAX_NOTE_LENGTH) {
            throw new TicketValidationException("Note message must not exceed " + MAX_NOTE_LENGTH + " characters");
        }

        User technician = requireTechnician(authenticatedUsername);
        Ticket ticket = requireOwnedTicket(ticketId, technician);

        Comment comment = new Comment();
        comment.setTicketId(ticket.getTicketId());
        comment.setAuthorId(technician.getId());
        comment.setAuthorName(technician.getName());
        comment.setAuthorRole(technician.getRole().name());
        comment.setMessage(request.getMessage().trim());
        comment.setInternal(true);
        comment.setCreatedAt(Instant.now());
        Comment saved = commentRepository.save(comment);

        Instant now = Instant.now();
        if (markFirstResponseIfNeeded(ticket, now)) {
            ticketRepository.save(ticket);
        }
        recordHistory(ticket, "INTERNAL_NOTE_ADDED", null, null, request.getMessage().trim(), technician, now);

        return toCommentResponse(saved);
    }

    public CommentResponse addPublicComment(String ticketId, String authenticatedUsername, InternalNoteRequest request) {
        if (request == null || !StringUtils.hasText(request.getMessage())) {
            throw new TicketValidationException("Comment message must not be blank");
        }
        if (request.getMessage().length() > MAX_NOTE_LENGTH) {
            throw new TicketValidationException("Comment message must not exceed " + MAX_NOTE_LENGTH + " characters");
        }

        User technician = requireTechnician(authenticatedUsername);
        Ticket ticket = requireOwnedTicket(ticketId, technician);

        Comment comment = new Comment();
        comment.setTicketId(ticket.getTicketId());
        comment.setAuthorId(technician.getId());
        comment.setAuthorName(technician.getName());
        comment.setAuthorRole(technician.getRole().name());
        comment.setMessage(request.getMessage().trim());
        comment.setInternal(false);
        comment.setCreatedAt(Instant.now());
        Comment saved = commentRepository.save(comment);

        Instant now = Instant.now();
        if (markFirstResponseIfNeeded(ticket, now)) {
            ticketRepository.save(ticket);
        }
        recordHistory(ticket, "COMMENT_ADDED", null, null, request.getMessage().trim(), technician, now);

        notificationService.notifyUser(ticket.getUserId(), NotificationType.COMMENT_ADDED, ticket.getTicketId(),
                "New Comment", "Support added a comment on your complaint " + ticket.getTicketId() + ".");

        return toCommentResponse(saved);
    }

    public SupervisorTicketDetailsResponse changeStatus(String ticketId, String authenticatedUsername,
                                                          ChangeStatusRequest request) {
        if (request == null || request.getStatus() == null) {
            throw new TicketValidationException("New status is required");
        }
        TicketStatus target = request.getStatus();
        if (target == TicketStatus.RESOLVED) {
            throw new TicketValidationException("Use the resolve action to mark a ticket RESOLVED");
        }
        if (target == TicketStatus.CLOSED || target == TicketStatus.REOPENED) {
            throw new TicketValidationException("This status is only set through the user confirmation/reopen workflow");
        }
        if (target == TicketStatus.CANCELLED || target == TicketStatus.REJECTED) {
            throw new TicketValidationException("Only a supervisor can cancel or reject a ticket");
        }

        User technician = requireTechnician(authenticatedUsername);
        Ticket ticket = requireOwnedTicket(ticketId, technician);

        Set<TicketStatus> allowed = ALLOWED_STATUS_TRANSITIONS.getOrDefault(ticket.getStatus(), Set.of());
        if (!allowed.contains(target)) {
            throw new TicketStateException("Cannot move a ticket from " + ticket.getStatus() + " to " + target);
        }

        TicketStatus previous = ticket.getStatus();
        Instant now = Instant.now();
        ticket.setStatus(target);
        ticket.setUpdatedAt(now);
        ticket.setUpdatedBy(authenticatedUsername);
        if (target == TicketStatus.IN_PROGRESS && ticket.getStartedAt() == null) {
            ticket.setStartedAt(now);
        }
        markFirstResponseIfNeeded(ticket, now);
        slaService.refresh(ticket);
        Ticket saved = ticketRepository.save(ticket);

        recordHistory(saved, "TECHNICIAN_STATUS_CHANGED", previous.name(), target.name(),
                StringUtils.hasText(request.getComment()) ? request.getComment().trim() : null, technician, now);

        notificationService.notifyUser(saved.getUserId(), NotificationType.STATUS_CHANGED, saved.getTicketId(),
                "Complaint Status Updated", "Your complaint " + saved.getTicketId() + " is now " + target + ".");

        return toDetails(saved);
    }

    public SupervisorTicketDetailsResponse resolveTicket(String ticketId, String authenticatedUsername,
                                                           ResolveTicketRequest request) {
        if (request == null || !StringUtils.hasText(request.getResolutionDetails())) {
            throw new TicketValidationException("Resolution details must not be blank");
        }
        if (request.getResolutionDetails().length() > MAX_RESOLUTION_DETAILS_LENGTH) {
            throw new TicketValidationException(
                    "Resolution details must not exceed " + MAX_RESOLUTION_DETAILS_LENGTH + " characters");
        }

        User technician = requireTechnician(authenticatedUsername);
        Ticket ticket = requireOwnedTicket(ticketId, technician);

        if (!RESOLVABLE_FROM.contains(ticket.getStatus())) {
            throw new TicketStateException("Ticket must be actively being worked on before it can be resolved");
        }

        TicketStatus previous = ticket.getStatus();
        Instant now = Instant.now();
        String details = request.getResolutionDetails().trim();

        ticket.setStatus(TicketStatus.RESOLVED);
        ticket.setResolvedAt(now);
        ticket.setResolutionDetails(details);
        ticket.setUpdatedAt(now);
        ticket.setUpdatedBy(authenticatedUsername);
        markFirstResponseIfNeeded(ticket, now);
        slaService.refresh(ticket);
        Ticket saved = ticketRepository.save(ticket);

        recordHistory(saved, "TICKET_RESOLVED", previous.name(), TicketStatus.RESOLVED.name(), details, technician, now);

        notificationService.notifyUser(saved.getUserId(), NotificationType.TICKET_RESOLVED, saved.getTicketId(),
                "Complaint Resolved",
                "Your complaint " + saved.getTicketId() + " has been marked as resolved. Please confirm the resolution.");

        return toDetails(saved);
    }

    // ------------------------------------------------------------------------------------

    private User requireTechnician(String authenticatedUsername) {
        User user = userRepository.findByUsername(authenticatedUsername)
                .orElseThrow(() -> new TicketValidationException("Authenticated user could not be resolved"));
        if (user.getRole() != Role.TECHNICIAN) {
            // Defense in depth only - this service is reached exclusively through endpoints
            // already gated to ROLE_TECHNICIAN at the security filter layer.
            throw new TicketAccessException("Not authorized for technician operations");
        }
        return user;
    }

    /**
     * Central ownership check reused by every read/write on a specific ticket. A well-formed
     * ticket ID that either does not exist or is assigned to a DIFFERENT technician is rejected
     * with the same generic "Ticket not found" message as a nonexistent ID, so a technician
     * cannot use response differences (or a hand-edited URL) to probe or reach another
     * technician's ticket. Never trusts a client-supplied technicianId - the comparison is always
     * against the server-resolved authenticated technician's own id.
     */
    private Ticket requireOwnedTicket(String ticketId, User technician) {
        if (ticketId == null || !TICKET_ID_PATTERN.matcher(ticketId).matches()) {
            throw new TicketValidationException("Invalid ticket ID format");
        }

        Ticket ticket = ticketRepository.findByTicketId(ticketId)
                .orElseThrow(() -> new TicketAccessException("Ticket not found"));

        if (!technician.getId().equals(ticket.getAssignedTechnicianId())) {
            log.warn("Technician '{}' attempted to access ticket {} assigned to a different technician",
                    technician.getUsername(), ticketId);
            throw new TicketAccessException("Ticket not found");
        }

        return ticket;
    }

    private boolean markFirstResponseIfNeeded(Ticket ticket, Instant now) {
        if (ticket.getFirstResponseAt() == null) {
            ticket.setFirstResponseAt(now);
            return true;
        }
        return false;
    }

    private void refreshAndPersistSla(Ticket ticket) {
        SlaStatus before = ticket.getSlaStatus();
        SlaStatus after = slaService.refresh(ticket);
        if (after != before) {
            ticketRepository.save(ticket);
        }
    }

    private TechnicianTicketSummaryResponse refreshAndSummarize(Ticket ticket) {
        refreshAndPersistSla(ticket);
        return toSummary(ticket);
    }

    private void recordHistory(Ticket ticket, String action, String previousValue, String newValue,
                                String comment, User performer, Instant timestamp) {
        try {
            TicketHistory history = new TicketHistory();
            history.setTicketId(ticket.getTicketId());
            history.setAction(action);
            history.setPreviousValue(previousValue);
            history.setNewValue(newValue);
            history.setComment(comment);
            history.setPerformedBy(performer.getUsername());
            history.setPerformedByRole(performer.getRole().name());
            history.setTimestamp(timestamp);
            ticketHistoryRepository.save(history);
        } catch (Exception ex) {
            log.error("Failed to record {} history for {}", action, ticket.getTicketId(), ex);
        }
    }

    private TechnicianTicketSummaryResponse toSummary(Ticket ticket) {
        return new TechnicianTicketSummaryResponse(
                ticket.getTicketId(),
                ticket.getTitle(),
                ticket.getUserName(),
                ticket.getDepartmentName(),
                ticket.getCategoryName(),
                ticket.getAssetId(),
                ticket.getPriority() == null ? null : ticket.getPriority().name(),
                ticket.getStatus() == null ? null : ticket.getStatus().name(),
                ticket.getSlaStatus() == null ? null : ticket.getSlaStatus().name(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt());
    }

    private SupervisorTicketDetailsResponse toDetails(Ticket ticket) {
        Asset asset = StringUtils.hasText(ticket.getAssetId())
                ? assetRepository.findByAssetId(ticket.getAssetId()).orElse(null)
                : null;

        return new SupervisorTicketDetailsResponse(
                ticket.getTicketId(),
                ticket.getTitle(),
                ticket.getDescription(),
                ticket.getCategoryId(),
                ticket.getCategoryName(),
                ticket.getPriority() == null ? null : ticket.getPriority().name(),
                ticket.getStatus() == null ? null : ticket.getStatus().name(),
                ticket.getUserName(),
                ticket.getUserEmail(),
                ticket.getPhone(),
                ticket.getDepartmentId(),
                ticket.getDepartmentName(),
                ticket.getLocation(),
                ticket.getAssetId(),
                ticket.getAssetTypeName(),
                asset == null ? null : asset.getSerialNumber(),
                asset == null ? null : asset.getManufacturer(),
                asset == null ? null : asset.getModel(),
                resolveUserName(ticket.getAssignedSupervisorId()),
                ticket.getAssignedTechnicianId(),
                resolveUserName(ticket.getAssignedTechnicianId()),
                ticket.getAssignedBy(),
                ticket.getAssignedAt(),
                ticket.getResponseDeadline(),
                ticket.getResolutionDeadline(),
                ticket.getSlaStatus() == null ? null : ticket.getSlaStatus().name(),
                ticket.getFirstResponseAt(),
                ticket.getResolutionDetails(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt(),
                ticket.getStartedAt(),
                ticket.getResolvedAt(),
                ticket.getClosedAt());
    }

    private String resolveUserName(String userId) {
        if (!StringUtils.hasText(userId)) {
            return null;
        }
        return userRepository.findById(userId).map(user -> user.getName()).orElse(null);
    }

    private TicketHistoryEntryResponse toHistoryEntry(TicketHistory history) {
        return new TicketHistoryEntryResponse(
                history.getAction(),
                history.getPreviousValue(),
                history.getNewValue(),
                history.getComment(),
                history.getPerformedBy(),
                history.getPerformedByRole(),
                history.getTimestamp());
    }

    private CommentResponse toCommentResponse(Comment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getAuthorName(),
                comment.getAuthorRole(),
                comment.getMessage(),
                comment.getCreatedAt());
    }
}
