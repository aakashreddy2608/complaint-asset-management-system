package com.example.demo.service;

import com.example.demo.dto.AddCommentRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.TicketCreateRequest;
import com.example.demo.dto.TicketCreateResponse;
import com.example.demo.dto.TicketDetailsResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.dto.TicketStatisticsResponse;
import com.example.demo.dto.TicketSummaryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketStateException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Asset;
import com.example.demo.model.AssetType;
import com.example.demo.model.Category;
import com.example.demo.model.Comment;
import com.example.demo.model.Department;
import com.example.demo.model.Ticket;
import com.example.demo.model.TicketHistory;
import com.example.demo.model.User;
import com.example.demo.model.enums.AssetStatus;
import com.example.demo.model.enums.NotificationType;
import com.example.demo.model.enums.TicketStatus;
import com.example.demo.repository.AssetRepository;
import com.example.demo.repository.AssetTypeRepository;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.CommentRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.TicketHistoryRepository;
import com.example.demo.repository.TicketRepository;
import com.example.demo.repository.UserRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);
    private static final int MAX_DUPLICATE_ID_RETRIES = 1;
    private static final Pattern TICKET_ID_PATTERN = Pattern.compile("^HD-\\d{4}-\\d{6}$");

    // A ticket is "reopenable" once support has considered it done - reopening from an earlier
    // in-flight status would just be restating the existing status, not a real reopen event.
    private static final Set<TicketStatus> REOPEN_ELIGIBLE_STATUSES = EnumSet.of(TicketStatus.RESOLVED, TicketStatus.CLOSED);

    private final TicketRepository ticketRepository;
    private final TicketHistoryRepository ticketHistoryRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;
    private final AssetRepository assetRepository;
    private final AssetTypeRepository assetTypeRepository;
    private final TicketIdGenerator ticketIdGenerator;
    private final Validator validator;
    private final MongoTemplate mongoTemplate;
    private final SlaService slaService;
    private final NotificationService notificationService;

    public TicketService(TicketRepository ticketRepository,
                          TicketHistoryRepository ticketHistoryRepository,
                          CommentRepository commentRepository,
                          UserRepository userRepository,
                          DepartmentRepository departmentRepository,
                          CategoryRepository categoryRepository,
                          AssetRepository assetRepository,
                          AssetTypeRepository assetTypeRepository,
                          TicketIdGenerator ticketIdGenerator,
                          Validator validator,
                          MongoTemplate mongoTemplate,
                          SlaService slaService,
                          NotificationService notificationService) {
        this.ticketRepository = ticketRepository;
        this.commentRepository = commentRepository;
        this.mongoTemplate = mongoTemplate;
        this.ticketHistoryRepository = ticketHistoryRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.assetRepository = assetRepository;
        this.assetTypeRepository = assetTypeRepository;
        this.ticketIdGenerator = ticketIdGenerator;
        this.validator = validator;
        this.slaService = slaService;
        this.notificationService = notificationService;
    }

    /**
     * Creates a ticket on behalf of {@code authenticatedUsername}. The caller's identity is
     * never taken from the request body — it must come from the security context, so a client
     * cannot submit a userId/userName/role and have it trusted.
     */
    public TicketCreateResponse createTicket(TicketCreateRequest request, String authenticatedUsername) {
        validateRequest(request);

        User currentUser = userRepository.findByUsername(authenticatedUsername)
                .orElseThrow(() -> new TicketValidationException("Authenticated user could not be resolved"));

        Department department = departmentRepository.findById(request.getDepartmentId())
                .filter(dept -> dept.isActive())
                .orElseThrow(() -> new TicketValidationException("Invalid or inactive department"));

        Category category = categoryRepository.findById(request.getCategoryId())
                .filter(cat -> cat.isActive())
                .orElseThrow(() -> new TicketValidationException("Invalid or inactive category"));

        Asset asset = null;
        if (StringUtils.hasText(request.getAssetId())) {
            asset = assetRepository.findByAssetId(request.getAssetId())
                    .orElseThrow(() -> new TicketValidationException("Unknown equipment ID: " + request.getAssetId()));
            // Never trust the client's dropdown selection alone (a forged request could name any
            // asset tag directly) - a retired/lost asset is no longer in active service and must
            // be rejected here even though RaiseTicketBean already excludes it from the dropdown.
            if (asset.getCurrentStatus() == AssetStatus.RETIRED || asset.getCurrentStatus() == AssetStatus.LOST) {
                throw new TicketValidationException(
                        "Equipment " + request.getAssetId() + " is no longer active and cannot be selected");
            }
            // The Equipment Type dropdown is only a client-side filter on which equipment to
            // display - the browser could submit any assetTypeId alongside any assetId regardless
            // of what the UI actually offered. If both are present, the relationship must hold; a
            // mismatch is rejected outright rather than silently trusting either value.
            if (StringUtils.hasText(request.getAssetTypeId())
                    && !request.getAssetTypeId().equals(asset.getAssetTypeId())) {
                throw new TicketValidationException(
                        "Selected equipment does not belong to the selected equipment type");
            }
        }

        Instant now = Instant.now();
        Ticket ticket = buildTicket(request, currentUser, department, category, asset, now);

        Ticket saved = saveWithUniqueTicketId(ticket);

        recordCreationHistory(saved, currentUser, now);

        notificationService.notifyUser(currentUser.getId(), NotificationType.TICKET_CREATED, saved.getTicketId(),
                "Complaint Received",
                "Your complaint " + saved.getTicketId() + " has been received successfully.");
        notificationService.notifyDepartmentSupervisors(saved.getDepartmentId(), NotificationType.TICKET_CREATED,
                saved.getTicketId(), "New Complaint",
                "A new " + saved.getPriority() + " priority complaint " + saved.getTicketId()
                        + " has been raised in the " + saved.getDepartmentName() + " department.");

        return new TicketCreateResponse(saved.getTicketId(), saved.getStatus().name(), saved.getCreatedAt(),
                "Complaint submitted successfully.");
    }

    private void validateRequest(TicketCreateRequest request) {
        Set<ConstraintViolation<TicketCreateRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .collect(Collectors.joining("; "));
            throw new TicketValidationException(message);
        }
    }

    private Ticket buildTicket(TicketCreateRequest request, User user, Department department,
                                Category category, Asset asset, Instant now) {
        Ticket ticket = new Ticket();
        ticket.setTicketId(ticketIdGenerator.nextTicketId());

        ticket.setUserId(user.getId());
        ticket.setUserName(user.getName());
        ticket.setUserEmail(user.getEmail());

        ticket.setDepartmentId(department.getId());
        ticket.setDepartmentName(department.getDepartmentName());

        ticket.setLocation(request.getLocation());
        ticket.setPhone(request.getPhone());

        if (asset != null) {
            // A known asset is the authoritative source for its own type; the client's
            // declared assetTypeId (if any) is only used as a hint when no assetId is given.
            ticket.setAssetId(asset.getAssetId());
            ticket.setAssetTypeId(asset.getAssetTypeId());
            ticket.setAssetTypeName(asset.getAssetTypeName());
        } else if (StringUtils.hasText(request.getAssetTypeId())) {
            AssetType assetType = assetTypeRepository.findById(request.getAssetTypeId())
                    .filter(type -> type.isActive())
                    .orElseThrow(() -> new TicketValidationException("Invalid or inactive equipment type"));
            ticket.setAssetTypeId(assetType.getId());
            ticket.setAssetTypeName(assetType.getName());
        }

        ticket.setCategoryId(category.getId());
        ticket.setCategoryName(category.getName());

        ticket.setPriority(request.getPriority());
        ticket.setTitle(request.getTitle());
        ticket.setDescription(request.getDescription());

        ticket.setStatus(TicketStatus.NEW);
        ticket.setCreatedAt(now);
        ticket.setUpdatedAt(now);
        ticket.setCreatedBy(user.getUsername());
        ticket.setUpdatedBy(user.getUsername());

        slaService.applyDeadlines(ticket);
        ticket.setSlaStatus(slaService.calculateStatus(ticket, now));

        return ticket;
    }

    private Ticket saveWithUniqueTicketId(Ticket ticket) {
        int attempts = 0;
        while (true) {
            try {
                return ticketRepository.save(ticket);
            } catch (DuplicateKeyException ex) {
                attempts++;
                if (attempts > MAX_DUPLICATE_ID_RETRIES) {
                    log.error("Ticket insert failed twice on a ticketId collision ({})", ticket.getTicketId(), ex);
                    throw new TicketValidationException("Could not create the ticket. Please try again.");
                }
                log.warn("Duplicate ticketId collision on {} - regenerating and retrying", ticket.getTicketId());
                ticket.setTicketId(ticketIdGenerator.nextTicketId());
            }
        }
    }

    private void recordCreationHistory(Ticket ticket, User user, Instant timestamp) {
        try {
            TicketHistory history = new TicketHistory();
            history.setTicketId(ticket.getTicketId());
            history.setAction("TICKET_CREATED");
            history.setPreviousValue(null);
            history.setNewValue(TicketStatus.NEW.name());
            history.setComment("Ticket created successfully.");
            history.setPerformedBy(user.getUsername());
            history.setPerformedByRole(user.getRole().name());
            history.setTimestamp(timestamp);
            ticketHistoryRepository.save(history);
        } catch (Exception ex) {
            // The ticket itself is already durably saved with a valid, unique ticketId. A
            // standalone MongoDB instance has no multi-document transaction to wrap this in, so
            // a lost initial-history write is logged for follow-up rather than failing (or
            // rolling back) a ticket that was otherwise created successfully.
            log.error("Failed to record TICKET_CREATED history for {}", ticket.getTicketId(), ex);
        }
    }

    // ------------------------------------------------------------------------------------
    // User-module read/write operations (Phase 5). Every method below resolves the caller
    // from the security context and, for a specific ticket, verifies ownership before any
    // data is returned or modified — never from a client-supplied id.
    // ------------------------------------------------------------------------------------

    /**
     * Per-status ticket counts for the authenticated user's dashboard, computed with a MongoDB
     * aggregation ($match + $group) rather than loading every ticket into the JVM.
     *
     * Status grouping used for the dashboard cards:
     *   OPEN            = NEW + ASSIGNED (awaiting support action, not yet actively worked)
     *   IN_PROGRESS     = IN_PROGRESS
     *   WAITING_FOR_USER= WAITING_FOR_USER
     *   RESOLVED        = RESOLVED
     *   CLOSED          = CLOSED
     *   REOPENED        = REOPENED
     *   TOTAL           = every ticket owned by the user, regardless of status
     */
    public TicketStatisticsResponse getUserStatistics(String authenticatedUsername) {
        User currentUser = requireUser(authenticatedUsername);

        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("userId").is(currentUser.getId())),
                Aggregation.group("status").count().as("count")
        );
        AggregationResults<Document> results = mongoTemplate.aggregate(aggregation, "tickets", Document.class);

        Map<String, Long> countsByStatus = new HashMap<>();
        for (Document doc : results.getMappedResults()) {
            countsByStatus.put(doc.getString("_id"), ((Number) doc.get("count")).longValue());
        }

        long total = countsByStatus.values().stream().mapToLong(value -> value.longValue()).sum();
        long open = countsByStatus.getOrDefault(TicketStatus.NEW.name(), 0L)
                + countsByStatus.getOrDefault(TicketStatus.ASSIGNED.name(), 0L);
        long inProgress = countsByStatus.getOrDefault(TicketStatus.IN_PROGRESS.name(), 0L);
        long waitingForUser = countsByStatus.getOrDefault(TicketStatus.WAITING_FOR_USER.name(), 0L);
        long resolved = countsByStatus.getOrDefault(TicketStatus.RESOLVED.name(), 0L);
        long closed = countsByStatus.getOrDefault(TicketStatus.CLOSED.name(), 0L);
        long reopened = countsByStatus.getOrDefault(TicketStatus.REOPENED.name(), 0L);

        return new TicketStatisticsResponse(total, open, inProgress, waitingForUser, resolved, closed, reopened);
    }

    /**
     * Paginated list of the authenticated user's own tickets, filtered and sorted at the
     * database level (skip/limit via {@link Pageable}) so the page size stays constant
     * regardless of how many tickets the user has raised over time.
     */
    public PagedResponse<TicketSummaryResponse> getMyTickets(String authenticatedUsername, TicketStatus statusFilter,
                                                               Pageable pageable) {
        User currentUser = requireUser(authenticatedUsername);

        Page<Ticket> page = statusFilter == null
                ? ticketRepository.findByUserId(currentUser.getId(), pageable)
                : ticketRepository.findByUserIdAndStatus(currentUser.getId(), statusFilter, pageable);

        List<TicketSummaryResponse> content = page.getContent().stream()
                .map(this::toSummary)
                .collect(Collectors.toList());

        return new PagedResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    public TicketDetailsResponse getTicketDetails(String ticketId, String authenticatedUsername) {
        Ticket ticket = requireOwnedTicket(ticketId, authenticatedUsername);
        return toDetails(ticket);
    }

    // Excludes INTERNAL_NOTE_ADDED entries - their comment text IS the internal note itself, so
    // returning them here would leak internal-only content to a normal user through the history
    // view even though getTicketComments() (below) correctly restricts internal=false comments.
    // This was a real gap found in Phase 10 security testing: history had no such filter at all.
    private static final Set<String> USER_HIDDEN_HISTORY_ACTIONS = Set.of("INTERNAL_NOTE_ADDED");

    public List<TicketHistoryEntryResponse> getTicketHistory(String ticketId, String authenticatedUsername) {
        Ticket ticket = requireOwnedTicket(ticketId, authenticatedUsername);
        return ticketHistoryRepository.findByTicketIdOrderByTimestampAsc(ticket.getTicketId()).stream()
                .filter(history -> !USER_HIDDEN_HISTORY_ACTIONS.contains(history.getAction()))
                .map(this::toHistoryEntry)
                .collect(Collectors.toList());
    }

    // Only internal=false comments are returned - a normal user never sees internal support
    // notes, regardless of what the ticket's history or assignment data contains.
    public List<CommentResponse> getTicketComments(String ticketId, String authenticatedUsername) {
        Ticket ticket = requireOwnedTicket(ticketId, authenticatedUsername);
        return commentRepository.findByTicketIdAndInternalOrderByCreatedAtAsc(ticket.getTicketId(), false).stream()
                .map(this::toCommentResponse)
                .collect(Collectors.toList());
    }

    // Enforced explicitly here (mirroring AddCommentRequest's own @Size(max=2000)) because this
    // method is called directly from the JSF bean with a hand-built request object - Spring MVC's
    // @Valid only fires for the REST controller's @RequestBody path, so the JSF path would
    // otherwise silently skip the DTO's own declared constraint. Found in Phase 10 validation testing.
    private static final int MAX_COMMENT_LENGTH = 2000;

    public CommentResponse addComment(String ticketId, String authenticatedUsername, AddCommentRequest request) {
        if (request == null || !StringUtils.hasText(request.getMessage())) {
            throw new TicketValidationException("Comment message must not be blank");
        }
        if (request.getMessage().length() > MAX_COMMENT_LENGTH) {
            throw new TicketValidationException("Comment message must not exceed " + MAX_COMMENT_LENGTH + " characters");
        }

        Ticket ticket = requireOwnedTicket(ticketId, authenticatedUsername);
        User currentUser = requireUser(authenticatedUsername);

        Comment comment = new Comment();
        comment.setTicketId(ticket.getTicketId());
        comment.setAuthorId(currentUser.getId());
        comment.setAuthorName(currentUser.getName());
        comment.setAuthorRole(currentUser.getRole().name());
        comment.setMessage(request.getMessage().trim());
        // A normal user can never author an internal support note - this is fixed here,
        // server-side, and never taken from client input (the request DTO has no such field).
        comment.setInternal(false);
        comment.setCreatedAt(Instant.now());

        CommentResponse response = toCommentResponse(commentRepository.save(comment));

        String preview = comment.getMessage().length() > 120
                ? comment.getMessage().substring(0, 117) + "..."
                : comment.getMessage();
        notificationService.notifyAssignedSupportStaff(ticket, NotificationType.USER_COMMENT_ADDED, "New Comment",
                "The student/faculty member commented on complaint " + ticket.getTicketId() + ": \"" + preview + "\"");

        return response;
    }

    /**
     * Implements the RESOLVED -> user confirms -> CLOSED workflow: only the ticket's owner can
     * confirm, and only while the ticket is actually RESOLVED. Closure by any other path (e.g. an
     * admin/supervisor override) is out of scope for this phase.
     */
    public TicketDetailsResponse confirmResolution(String ticketId, String authenticatedUsername) {
        Ticket ticket = requireOwnedTicket(ticketId, authenticatedUsername);
        if (ticket.getStatus() != TicketStatus.RESOLVED) {
            throw new TicketStateException("Only a ticket that is RESOLVED can have its resolution confirmed");
        }

        User currentUser = requireUser(authenticatedUsername);
        TicketStatus previousStatus = ticket.getStatus();
        Instant now = Instant.now();

        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setClosedAt(now);
        ticket.setUpdatedAt(now);
        ticket.setUpdatedBy(authenticatedUsername);
        Ticket saved = ticketRepository.save(ticket);

        recordUserActionHistory(saved, currentUser, "USER_CONFIRMED_RESOLUTION", previousStatus.name(),
                TicketStatus.CLOSED.name(), "User confirmed the issue is resolved.", now);

        notificationService.notifyAssignedSupportStaff(saved, NotificationType.RESOLUTION_CONFIRMED,
                "Resolution Confirmed", "Student/faculty member has confirmed resolution for complaint " + saved.getTicketId() + ".");

        return toDetails(saved);
    }

    /**
     * Implements the controlled reopen workflow: only the ticket's owner can reopen, and only
     * from RESOLVED or CLOSED - a ticket still in an active support state cannot be "reopened"
     * because it was never closed out.
     */
    public TicketDetailsResponse reopenTicket(String ticketId, String authenticatedUsername) {
        Ticket ticket = requireOwnedTicket(ticketId, authenticatedUsername);
        if (!REOPEN_ELIGIBLE_STATUSES.contains(ticket.getStatus())) {
            throw new TicketStateException("Only a RESOLVED or CLOSED ticket can be reopened");
        }

        User currentUser = requireUser(authenticatedUsername);
        TicketStatus previousStatus = ticket.getStatus();
        Instant now = Instant.now();

        ticket.setStatus(TicketStatus.REOPENED);
        ticket.setUpdatedAt(now);
        ticket.setUpdatedBy(authenticatedUsername);
        // A reopened ticket starts a fresh SLA-monitoring cycle worth re-alerting on, even though
        // its deadlines (unlike a priority change) are not recomputed.
        ticket.setSlaAtRiskNotified(false);
        ticket.setSlaBreachedNotified(false);
        Ticket saved = ticketRepository.save(ticket);

        recordUserActionHistory(saved, currentUser, "REOPENED", previousStatus.name(),
                TicketStatus.REOPENED.name(), "User reported the issue is not resolved.", now);

        notificationService.notifyAssignedSupportStaff(saved, NotificationType.TICKET_REOPENED, "Complaint Reopened",
                "Complaint " + saved.getTicketId() + " has been reopened by the student/faculty member.");

        return toDetails(saved);
    }

    private User requireUser(String authenticatedUsername) {
        return userRepository.findByUsername(authenticatedUsername)
                .orElseThrow(() -> new TicketValidationException("Authenticated user could not be resolved"));
    }

    /**
     * Central ownership check reused by every read/write operation on a specific ticket. A
     * malformed ticket ID is rejected as a validation error; a well-formed ticket ID that either
     * does not exist or belongs to a different user is rejected with the SAME generic message,
     * so a caller cannot use response differences to probe for another user's ticket.
     */
    private Ticket requireOwnedTicket(String ticketId, String authenticatedUsername) {
        if (ticketId == null || !TICKET_ID_PATTERN.matcher(ticketId).matches()) {
            throw new TicketValidationException("Invalid ticket ID format");
        }

        User currentUser = requireUser(authenticatedUsername);
        Ticket ticket = ticketRepository.findByTicketId(ticketId)
                .orElseThrow(() -> new TicketAccessException("Ticket not found"));

        if (!ticket.getUserId().equals(currentUser.getId())) {
            log.warn("User '{}' attempted to access ticket {} owned by another user", authenticatedUsername, ticketId);
            throw new TicketAccessException("Ticket not found");
        }

        return ticket;
    }

    private void recordUserActionHistory(Ticket ticket, User performer, String action, String previousValue,
                                          String newValue, String comment, Instant timestamp) {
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

    private TicketSummaryResponse toSummary(Ticket ticket) {
        return new TicketSummaryResponse(
                ticket.getTicketId(),
                ticket.getTitle(),
                ticket.getCategoryName(),
                ticket.getPriority() == null ? null : ticket.getPriority().name(),
                ticket.getStatus() == null ? null : ticket.getStatus().name(),
                ticket.getAssetId(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt());
    }

    private TicketDetailsResponse toDetails(Ticket ticket) {
        return new TicketDetailsResponse(
                ticket.getTicketId(),
                ticket.getTitle(),
                ticket.getDescription(),
                ticket.getCategoryName(),
                ticket.getPriority() == null ? null : ticket.getPriority().name(),
                ticket.getStatus() == null ? null : ticket.getStatus().name(),
                ticket.getAssetId(),
                ticket.getAssetTypeName(),
                ticket.getLocation(),
                ticket.getPhone(),
                ticket.getUserName(),
                ticket.getDepartmentName(),
                resolveUserName(ticket.getAssignedSupervisorId()),
                resolveUserName(ticket.getAssignedTechnicianId()),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt(),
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
