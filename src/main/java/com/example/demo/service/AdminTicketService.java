package com.example.demo.service;

import com.example.demo.dto.CancelTicketRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.SupervisorTicketDetailsResponse;
import com.example.demo.dto.SupervisorTicketSummaryResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketStateException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Asset;
import com.example.demo.model.Comment;
import com.example.demo.model.Ticket;
import com.example.demo.model.TicketHistory;
import com.example.demo.model.User;
import com.example.demo.model.enums.SlaStatus;
import com.example.demo.model.enums.TicketPriority;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.repository.AssetRepository;
import com.example.demo.repository.CommentRepository;
import com.example.demo.repository.TicketHistoryRepository;
import com.example.demo.repository.TicketRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * System-wide ticket visibility for Admin - unlike Supervisor (department-scoped) or User (own
 * tickets only), Admin can search/filter/view any ticket in the organization. Reuses the exact
 * same detail/summary DTOs as the Supervisor module (SupervisorTicketSummaryResponse /
 * SupervisorTicketDetailsResponse) since the data shape needed is identical, avoiding duplicate
 * DTOs. Admin's own action set is deliberately narrow (view + controlled cancellation) - the
 * full assign/status/priority/resolve workflow already belongs to Supervisor and is not
 * duplicated here.
 */
@Service
public class AdminTicketService {

    private static final Pattern TICKET_ID_PATTERN = Pattern.compile("^HD-\\d{4}-\\d{6}$");
    private static final Set<TicketStatus> NOT_CANCELLABLE = EnumSet.of(
            TicketStatus.RESOLVED, TicketStatus.CLOSED, TicketStatus.CANCELLED, TicketStatus.REJECTED);

    private final TicketRepository ticketRepository;
    private final TicketHistoryRepository ticketHistoryRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final AssetRepository assetRepository;
    private final MongoTemplate mongoTemplate;

    public AdminTicketService(TicketRepository ticketRepository, TicketHistoryRepository ticketHistoryRepository,
                               CommentRepository commentRepository, UserRepository userRepository,
                               AssetRepository assetRepository, MongoTemplate mongoTemplate) {
        this.ticketRepository = ticketRepository;
        this.ticketHistoryRepository = ticketHistoryRepository;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.assetRepository = assetRepository;
        this.mongoTemplate = mongoTemplate;
    }

    public PagedResponse<SupervisorTicketSummaryResponse> search(String ticketId, String departmentId,
                                                                   TicketStatus status, TicketPriority priority,
                                                                   String categoryId, Pageable pageable) {
        return search(ticketId, departmentId, status, priority, categoryId, null, null, null, pageable);
    }

    /**
     * Reporting-oriented overload (Phase 9): adds an optional SLA-status filter and an optional
     * createdAt date range on top of the existing filters, backing the Admin Reports page. The
     * original 6-arg overload above is kept unchanged for existing callers (AdminTicketController,
     * AdminTicketsBean) so nothing that already works needs to change.
     */
    public PagedResponse<SupervisorTicketSummaryResponse> search(String ticketId, String departmentId,
                                                                   TicketStatus status, TicketPriority priority,
                                                                   String categoryId, SlaStatus slaStatus,
                                                                   Instant createdFrom, Instant createdTo,
                                                                   Pageable pageable) {
        Query countQuery = buildSearchQuery(ticketId, departmentId, status, priority, categoryId, slaStatus,
                createdFrom, createdTo);
        long total = mongoTemplate.count(countQuery, Ticket.class);

        Query pageQuery = Query.of(countQuery).with(pageable);
        List<Ticket> tickets = mongoTemplate.find(pageQuery, Ticket.class);

        List<SupervisorTicketSummaryResponse> content = tickets.stream()
                .map(this::toSummary)
                .collect(Collectors.toList());

        int totalPages = pageable.getPageSize() == 0 ? 1 : (int) Math.ceil((double) total / pageable.getPageSize());
        return new PagedResponse<>(content, pageable.getPageNumber(), pageable.getPageSize(), total, totalPages);
    }

    // Bounded row cap for CSV export - a report is meant to be reviewed/filtered down, not an
    // unbounded database dump; this protects memory/response size while still covering any
    // realistic report size for an internship-scale deployment.
    private static final int EXPORT_ROW_LIMIT = 5000;

    /**
     * Same filters as {@link #search}, but returns every matching row (up to a bounded cap)
     * rather than one page - used by CSV export so the exported file matches the selected filters
     * exactly, not just the currently-displayed page.
     */
    public List<SupervisorTicketSummaryResponse> searchForExport(String ticketId, String departmentId,
                                                                   TicketStatus status, TicketPriority priority,
                                                                   String categoryId, SlaStatus slaStatus,
                                                                   Instant createdFrom, Instant createdTo) {
        Query query = buildSearchQuery(ticketId, departmentId, status, priority, categoryId, slaStatus,
                createdFrom, createdTo);
        query.with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(EXPORT_ROW_LIMIT);
        return mongoTemplate.find(query, Ticket.class).stream()
                .map(this::toSummary)
                .collect(Collectors.toList());
    }

    private Query buildSearchQuery(String ticketId, String departmentId, TicketStatus status, TicketPriority priority,
                                    String categoryId, SlaStatus slaStatus, Instant createdFrom, Instant createdTo) {
        List<Criteria> clauses = new java.util.ArrayList<>();
        if (StringUtils.hasText(ticketId)) {
            clauses.add(Criteria.where("ticketId").regex(Pattern.quote(ticketId.trim()), "i"));
        }
        if (StringUtils.hasText(departmentId)) {
            clauses.add(Criteria.where("departmentId").is(departmentId));
        }
        if (status != null) {
            clauses.add(Criteria.where("status").is(status));
        }
        if (priority != null) {
            clauses.add(Criteria.where("priority").is(priority));
        }
        if (StringUtils.hasText(categoryId)) {
            clauses.add(Criteria.where("categoryId").is(categoryId));
        }
        if (slaStatus != null) {
            clauses.add(Criteria.where("slaStatus").is(slaStatus));
        }
        if (createdFrom != null || createdTo != null) {
            Criteria dateCriteria = Criteria.where("createdAt");
            if (createdFrom != null) {
                dateCriteria = dateCriteria.gte(createdFrom);
            }
            if (createdTo != null) {
                dateCriteria = dateCriteria.lte(createdTo);
            }
            clauses.add(dateCriteria);
        }

        Query query = new Query();
        if (!clauses.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(clauses.toArray(new Criteria[0])));
        }
        return query;
    }

    public SupervisorTicketDetailsResponse getTicketDetails(String ticketId) {
        return toDetails(requireTicket(ticketId));
    }

    public List<TicketHistoryEntryResponse> getTicketHistory(String ticketId) {
        Ticket ticket = requireTicket(ticketId);
        return ticketHistoryRepository.findByTicketIdOrderByTimestampAsc(ticket.getTicketId()).stream()
                .map(this::toHistoryEntry)
                .collect(Collectors.toList());
    }

    public List<CommentResponse> getComments(String ticketId, boolean internal) {
        Ticket ticket = requireTicket(ticketId);
        return commentRepository.findByTicketIdAndInternalOrderByCreatedAtAsc(ticket.getTicketId(), internal).stream()
                .map(this::toCommentResponse)
                .collect(Collectors.toList());
    }

    /**
     * The only administrative ticket action for this phase: a controlled removal from active
     * workflow via CANCELLED (never a permanent delete - tickets are organizational records).
     */
    public SupervisorTicketDetailsResponse cancelTicket(String ticketId, CancelTicketRequest request,
                                                         String performedByUsername) {
        if (request == null || !StringUtils.hasText(request.getReason())) {
            throw new TicketValidationException("A cancellation reason is required");
        }
        Ticket ticket = requireTicket(ticketId);
        if (NOT_CANCELLABLE.contains(ticket.getStatus())) {
            throw new TicketStateException("Cannot cancel a ticket that is " + ticket.getStatus());
        }

        User admin = userRepository.findByUsername(performedByUsername)
                .orElseThrow(() -> new TicketValidationException("Authenticated user could not be resolved"));

        TicketStatus previous = ticket.getStatus();
        Instant now = Instant.now();
        ticket.setStatus(TicketStatus.CANCELLED);
        ticket.setUpdatedAt(now);
        ticket.setUpdatedBy(performedByUsername);
        Ticket saved = ticketRepository.save(ticket);

        TicketHistory history = new TicketHistory();
        history.setTicketId(saved.getTicketId());
        history.setAction("STATUS_CHANGED");
        history.setPreviousValue(previous.name());
        history.setNewValue(TicketStatus.CANCELLED.name());
        history.setComment("Cancelled by administrator: " + request.getReason().trim());
        history.setPerformedBy(admin.getUsername());
        history.setPerformedByRole(admin.getRole().name());
        history.setTimestamp(now);
        ticketHistoryRepository.save(history);

        return toDetails(saved);
    }

    private Ticket requireTicket(String ticketId) {
        if (ticketId == null || !TICKET_ID_PATTERN.matcher(ticketId).matches()) {
            throw new TicketValidationException("Invalid ticket ID format");
        }
        return ticketRepository.findByTicketId(ticketId)
                .orElseThrow(() -> new TicketAccessException("Ticket not found"));
    }

    private SupervisorTicketSummaryResponse toSummary(Ticket ticket) {
        return new SupervisorTicketSummaryResponse(
                ticket.getTicketId(),
                ticket.getTitle(),
                ticket.getUserName(),
                ticket.getDepartmentName(),
                ticket.getAssetId(),
                ticket.getCategoryName(),
                ticket.getPriority() == null ? null : ticket.getPriority().name(),
                ticket.getStatus() == null ? null : ticket.getStatus().name(),
                ticket.getSlaStatus() == null ? null : ticket.getSlaStatus().name(),
                resolveUserName(ticket.getAssignedTechnicianId()),
                ticket.getCreatedAt());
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
