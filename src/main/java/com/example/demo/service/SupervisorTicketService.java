package com.example.demo.service;

import com.example.demo.dto.AssignTicketRequest;
import com.example.demo.dto.ChangeCategoryRequest;
import com.example.demo.dto.ChangePriorityRequest;
import com.example.demo.dto.ChangeStatusRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.InternalNoteRequest;
import com.example.demo.dto.PagedResponse;
import com.example.demo.dto.ResolveTicketRequest;
import com.example.demo.dto.SupervisorStatisticsResponse;
import com.example.demo.dto.SupervisorTicketDetailsResponse;
import com.example.demo.dto.SupervisorTicketSummaryResponse;
import com.example.demo.dto.TechnicianOptionResponse;
import com.example.demo.dto.TicketHistoryEntryResponse;
import com.example.demo.exception.TicketAccessException;
import com.example.demo.exception.TicketStateException;
import com.example.demo.exception.TicketValidationException;
import com.example.demo.model.Asset;
import com.example.demo.model.Category;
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
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.CommentRepository;
import com.example.demo.repository.TicketHistoryRepository;
import com.example.demo.repository.TicketRepository;
import com.example.demo.repository.UserRepository;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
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
 * Supervisor-side ticket management: department-scoped queue/details, assignment, status/
 * priority/category changes, internal notes, and resolution. Every method resolves the caller
 * from the security context and enforces department scope centrally via
 * {@link #requireDeptScopedTicket} - never from a client-supplied departmentId/ticketId pair.
 */
@Service
public class SupervisorTicketService {

    private static final Logger log = LoggerFactory.getLogger(SupervisorTicketService.class);
    private static final Pattern TICKET_ID_PATTERN = Pattern.compile("^HD-\\d{4}-\\d{6}$");

    // Explicit status transition rules for the generic "change status" action. RESOLVED is
    // reachable only via resolveTicket() (it requires resolutionDetails + SLA completion calc);
    // CLOSED and REOPENED are reachable only through the Phase 5 user-confirmation/reopen
    // workflow, not directly by a supervisor. Any (status -> not in this map's value set) is
    // rejected, including every transition out of CANCELLED/REJECTED (terminal).
    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED_STATUS_TRANSITIONS = new EnumMap<>(TicketStatus.class);
    static {
        ALLOWED_STATUS_TRANSITIONS.put(TicketStatus.NEW, EnumSet.of(TicketStatus.ASSIGNED, TicketStatus.CANCELLED, TicketStatus.REJECTED));
        ALLOWED_STATUS_TRANSITIONS.put(TicketStatus.ASSIGNED, EnumSet.of(TicketStatus.IN_PROGRESS, TicketStatus.CANCELLED, TicketStatus.REJECTED));
        ALLOWED_STATUS_TRANSITIONS.put(TicketStatus.IN_PROGRESS, EnumSet.of(TicketStatus.WAITING_FOR_USER, TicketStatus.CANCELLED));
        ALLOWED_STATUS_TRANSITIONS.put(TicketStatus.WAITING_FOR_USER, EnumSet.of(TicketStatus.IN_PROGRESS, TicketStatus.CANCELLED));
        ALLOWED_STATUS_TRANSITIONS.put(TicketStatus.REOPENED, EnumSet.of(TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS));
    }

    // A ticket must be actively being worked before a supervisor can resolve it.
    private static final Set<TicketStatus> RESOLVABLE_FROM = EnumSet.of(
            TicketStatus.IN_PROGRESS, TicketStatus.WAITING_FOR_USER, TicketStatus.REOPENED);

    // Assignment is meaningless once a ticket is terminally closed out.
    private static final Set<TicketStatus> NOT_ASSIGNABLE = EnumSet.of(
            TicketStatus.CANCELLED, TicketStatus.REJECTED, TicketStatus.CLOSED);

    private final TicketRepository ticketRepository;
    private final TicketHistoryRepository ticketHistoryRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final AssetRepository assetRepository;
    private final MongoTemplate mongoTemplate;
    private final SlaService slaService;
    private final NotificationService notificationService;

    public SupervisorTicketService(TicketRepository ticketRepository,
                                    TicketHistoryRepository ticketHistoryRepository,
                                    CommentRepository commentRepository,
                                    UserRepository userRepository,
                                    CategoryRepository categoryRepository,
                                    AssetRepository assetRepository,
                                    MongoTemplate mongoTemplate,
                                    SlaService slaService,
                                    NotificationService notificationService) {
        this.ticketRepository = ticketRepository;
        this.ticketHistoryRepository = ticketHistoryRepository;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.assetRepository = assetRepository;
        this.mongoTemplate = mongoTemplate;
        this.slaService = slaService;
        this.notificationService = notificationService;
    }

    /**
     * Department ticket counts plus live SLA at-risk/breached counts. The status counts come
     * from a MongoDB aggregation; the SLA counts are computed on the department's current OPEN
     * caseload (bounded, not the whole organization) rather than trusted from each ticket's
     * possibly-stale stored slaStatus field, so the dashboard is always live.
     */
    public SupervisorStatisticsResponse getDepartmentStatistics(String authenticatedUsername) {
        User supervisor = requireSupervisor(authenticatedUsername);
        String departmentId = supervisor.getDepartmentId();
        boolean allDepartments = supervisor.isAllDepartmentsAccess();

        // Test-scope accounts (allDepartmentsAccess=true) omit the department match entirely,
        // aggregating system-wide instead of one department - every normal supervisor keeps the
        // exact match-by-department-id behavior this had before the flag existed.
        Aggregation aggregation = allDepartments
                ? Aggregation.newAggregation(Aggregation.group("status").count().as("count"))
                : Aggregation.newAggregation(
                        Aggregation.match(Criteria.where("departmentId").is(departmentId)),
                        Aggregation.group("status").count().as("count"));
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

        List<Ticket> openTickets = allDepartments
                ? ticketRepository.findByStatusIn(new ArrayList<>(SlaService.OPEN_STATUSES))
                : ticketRepository.findByDepartmentIdAndStatusIn(
                        departmentId, new ArrayList<>(SlaService.OPEN_STATUSES));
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
     * Paginated, department-scoped ticket queue. Filtered and paged at the database level. SLA
     * status is refreshed (and persisted if it changed) for just the tickets on this page, so
     * the queue's SLA column - and any fresh breach escalation - stays accurate without a
     * background job touching the whole collection.
     */
    public PagedResponse<SupervisorTicketSummaryResponse> getDepartmentTickets(String authenticatedUsername,
                                                                                TicketStatus statusFilter,
                                                                                Pageable pageable) {
        User supervisor = requireSupervisor(authenticatedUsername);
        String departmentId = supervisor.getDepartmentId();

        Page<Ticket> page;
        if (supervisor.isAllDepartmentsAccess()) {
            page = statusFilter == null
                    ? ticketRepository.findAll(pageable)
                    : ticketRepository.findByStatus(statusFilter, pageable);
        } else {
            page = statusFilter == null
                    ? ticketRepository.findByDepartmentId(departmentId, pageable)
                    : ticketRepository.findByDepartmentIdAndStatus(departmentId, statusFilter, pageable);
        }

        List<SupervisorTicketSummaryResponse> content = page.getContent().stream()
                .map(this::refreshAndSummarize)
                .collect(Collectors.toList());

        return new PagedResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    public SupervisorTicketDetailsResponse getTicketDetails(String ticketId, String authenticatedUsername) {
        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);
        refreshAndPersistSla(ticket);
        return toDetails(ticket);
    }

    public List<TicketHistoryEntryResponse> getTicketHistory(String ticketId, String authenticatedUsername) {
        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);
        return ticketHistoryRepository.findByTicketIdOrderByTimestampAsc(ticket.getTicketId()).stream()
                .map(this::toHistoryEntry)
                .collect(Collectors.toList());
    }

    public List<CommentResponse> getPublicComments(String ticketId, String authenticatedUsername) {
        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);
        return commentRepository.findByTicketIdAndInternalOrderByCreatedAtAsc(ticket.getTicketId(), false).stream()
                .map(this::toCommentResponse)
                .collect(Collectors.toList());
    }

    // A supervisor sees internal notes too - only a normal USER is restricted to internal=false
    // (enforced separately in TicketService, which normal users go through).
    public List<CommentResponse> getInternalNotes(String ticketId, String authenticatedUsername) {
        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);
        return commentRepository.findByTicketIdAndInternalOrderByCreatedAtAsc(ticket.getTicketId(), true).stream()
                .map(this::toCommentResponse)
                .collect(Collectors.toList());
    }

    // Enforced explicitly (mirroring InternalNoteRequest/ResolveTicketRequest's own @Size) because
    // these methods are called directly from JSF beans with hand-built request objects - Spring
    // MVC's @Valid only fires for the REST controller's @RequestBody path. Found in Phase 10
    // validation testing (a 5000-char comment was previously accepted with no length check at all).
    private static final int MAX_NOTE_LENGTH = 2000;
    private static final int MAX_RESOLUTION_DETAILS_LENGTH = 4000;

    public CommentResponse addInternalNote(String ticketId, String authenticatedUsername, InternalNoteRequest request) {
        if (request == null || !StringUtils.hasText(request.getMessage())) {
            throw new TicketValidationException("Note message must not be blank");
        }
        if (request.getMessage().length() > MAX_NOTE_LENGTH) {
            throw new TicketValidationException("Note message must not exceed " + MAX_NOTE_LENGTH + " characters");
        }

        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);

        Comment comment = new Comment();
        comment.setTicketId(ticket.getTicketId());
        comment.setAuthorId(supervisor.getId());
        comment.setAuthorName(supervisor.getName());
        comment.setAuthorRole(supervisor.getRole().name());
        comment.setMessage(request.getMessage().trim());
        // Fixed true server-side because only a request DTO with no such field reaches here for
        // a normal user's public comment - a supervisor's note is always internal by definition
        // of this endpoint, never taken from client input.
        comment.setInternal(true);
        comment.setCreatedAt(Instant.now());
        Comment saved = commentRepository.save(comment);

        Instant now = Instant.now();
        if (markFirstResponseIfNeeded(ticket, now)) {
            ticketRepository.save(ticket);
        }
        recordHistory(ticket, "INTERNAL_NOTE_ADDED", null, null, request.getMessage().trim(), supervisor, now);

        return toCommentResponse(saved);
    }

    /**
     * A user-visible comment authored by support (as opposed to an internal note). Distinct from
     * addInternalNote only in the internal flag and audience - the ticket owner is notified here,
     * where an internal note deliberately notifies no one outside support.
     */
    public CommentResponse addPublicComment(String ticketId, String authenticatedUsername, InternalNoteRequest request) {
        if (request == null || !StringUtils.hasText(request.getMessage())) {
            throw new TicketValidationException("Comment message must not be blank");
        }
        if (request.getMessage().length() > MAX_NOTE_LENGTH) {
            throw new TicketValidationException("Comment message must not exceed " + MAX_NOTE_LENGTH + " characters");
        }

        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);

        Comment comment = new Comment();
        comment.setTicketId(ticket.getTicketId());
        comment.setAuthorId(supervisor.getId());
        comment.setAuthorName(supervisor.getName());
        comment.setAuthorRole(supervisor.getRole().name());
        comment.setMessage(request.getMessage().trim());
        comment.setInternal(false);
        comment.setCreatedAt(Instant.now());
        Comment saved = commentRepository.save(comment);

        Instant now = Instant.now();
        if (markFirstResponseIfNeeded(ticket, now)) {
            ticketRepository.save(ticket);
        }
        recordHistory(ticket, "COMMENT_ADDED", null, null, request.getMessage().trim(), supervisor, now);

        notificationService.notifyUser(ticket.getUserId(), NotificationType.COMMENT_ADDED, ticket.getTicketId(),
                "New Comment", "Support added a comment on your complaint " + ticket.getTicketId() + ".");

        return toCommentResponse(saved);
    }

    public List<TechnicianOptionResponse> getTechnicians(String authenticatedUsername) {
        User supervisor = requireSupervisor(authenticatedUsername);
        List<User> pool = supervisor.isAllDepartmentsAccess()
                ? userRepository.findByRole(Role.TECHNICIAN)
                : userRepository.findByDepartmentId(supervisor.getDepartmentId());
        return pool.stream()
                .filter(u -> u.getRole() == Role.TECHNICIAN)
                .filter(user -> user.isActive())
                .map(u -> new TechnicianOptionResponse(u.getId(), u.getName()))
                .collect(Collectors.toList());
    }

    public SupervisorTicketDetailsResponse assignTicket(String ticketId, String authenticatedUsername,
                                                          AssignTicketRequest request) {
        if (request == null || !StringUtils.hasText(request.getTechnicianId())) {
            throw new TicketValidationException("technicianId is required");
        }

        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);

        if (NOT_ASSIGNABLE.contains(ticket.getStatus())) {
            throw new TicketStateException("Cannot assign a ticket that is " + ticket.getStatus());
        }

        // Compared against the TICKET's own department, not the supervisor's - for a normal
        // single-department supervisor these are already guaranteed equal here (requireDeptScopedTicket
        // above only lets the method reach this point when they match), so this is a no-op change
        // for every existing account; it's what correctly lets an all-departments test account
        // assign a technician who actually belongs to the ticket's real department.
        User technician = userRepository.findById(request.getTechnicianId())
                .filter(u -> u.getRole() == Role.TECHNICIAN)
                .filter(user -> user.isActive())
                .filter(u -> ticket.getDepartmentId().equals(u.getDepartmentId()))
                .orElseThrow(() -> new TicketValidationException("Unknown technician, or technician is outside this department"));

        String previousTechnicianId = ticket.getAssignedTechnicianId();
        boolean isReassignment = StringUtils.hasText(previousTechnicianId);
        TicketStatus previousStatus = ticket.getStatus();

        Instant now = Instant.now();
        ticket.setAssignedTechnicianId(technician.getId());
        ticket.setAssignedSupervisorId(supervisor.getId());
        ticket.setAssignedBy(authenticatedUsername);
        ticket.setAssignedAt(now);
        ticket.setUpdatedAt(now);
        ticket.setUpdatedBy(authenticatedUsername);
        if (ticket.getStatus() == TicketStatus.NEW) {
            ticket.setStatus(TicketStatus.ASSIGNED);
        }
        markFirstResponseIfNeeded(ticket, now);
        slaService.refresh(ticket);
        Ticket saved = ticketRepository.save(ticket);

        recordHistory(saved, isReassignment ? "TICKET_REASSIGNED" : "TICKET_ASSIGNED",
                previousTechnicianId, technician.getId(), null, supervisor, now);
        if (previousStatus == TicketStatus.NEW && saved.getStatus() == TicketStatus.ASSIGNED) {
            recordHistory(saved, "STATUS_CHANGED", previousStatus.name(), TicketStatus.ASSIGNED.name(),
                    "Automatically updated on assignment.", supervisor, now);
            notificationService.notifyUser(saved.getUserId(), NotificationType.STATUS_CHANGED, saved.getTicketId(),
                    "Complaint Status Updated", "Your complaint " + saved.getTicketId() + " is now ASSIGNED.");
        }

        notificationService.notifyUser(technician.getId(),
                isReassignment ? NotificationType.TICKET_REASSIGNED : NotificationType.TICKET_ASSIGNED,
                saved.getTicketId(), isReassignment ? "Complaint Reassigned" : "Complaint Assigned",
                "Complaint " + saved.getTicketId() + " has been assigned to you.");

        return toDetails(saved);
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

        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);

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
        slaService.refresh(ticket);
        Ticket saved = ticketRepository.save(ticket);

        recordHistory(saved, "STATUS_CHANGED", previous.name(), target.name(),
                StringUtils.hasText(request.getComment()) ? request.getComment().trim() : null, supervisor, now);

        notificationService.notifyUser(saved.getUserId(), NotificationType.STATUS_CHANGED, saved.getTicketId(),
                "Complaint Status Updated", "Your complaint " + saved.getTicketId() + " is now " + target + ".");

        return toDetails(saved);
    }

    public SupervisorTicketDetailsResponse changePriority(String ticketId, String authenticatedUsername,
                                                            ChangePriorityRequest request) {
        if (request == null || request.getPriority() == null) {
            throw new TicketValidationException("Priority is required");
        }

        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);

        TicketPriority previous = ticket.getPriority();
        TicketPriority next = request.getPriority();
        if (previous == next) {
            return toDetails(ticket);
        }

        Instant now = Instant.now();
        ticket.setPriority(next);
        ticket.setUpdatedAt(now);
        ticket.setUpdatedBy(authenticatedUsername);
        // Recomputed from the ticket's ORIGINAL createdAt, not from now - changing priority
        // must not silently grant back time that has already elapsed.
        slaService.applyDeadlines(ticket);
        slaService.refresh(ticket);
        Ticket saved = ticketRepository.save(ticket);

        recordHistory(saved, "PRIORITY_CHANGED", previous == null ? null : previous.name(), next.name(),
                null, supervisor, now);

        notificationService.notifyUser(saved.getUserId(), NotificationType.PRIORITY_CHANGED, saved.getTicketId(),
                "Complaint Priority Updated", "Your complaint " + saved.getTicketId() + " priority was changed to " + next + ".");

        return toDetails(saved);
    }

    public SupervisorTicketDetailsResponse changeCategory(String ticketId, String authenticatedUsername,
                                                            ChangeCategoryRequest request) {
        if (request == null || !StringUtils.hasText(request.getCategoryId())) {
            throw new TicketValidationException("categoryId is required");
        }

        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);

        Category category = categoryRepository.findById(request.getCategoryId())
                .filter(cat -> cat.isActive())
                .orElseThrow(() -> new TicketValidationException("Invalid or inactive category"));

        String previousName = ticket.getCategoryName();
        if (category.getId().equals(ticket.getCategoryId())) {
            return toDetails(ticket);
        }

        Instant now = Instant.now();
        ticket.setCategoryId(category.getId());
        ticket.setCategoryName(category.getName());
        ticket.setUpdatedAt(now);
        ticket.setUpdatedBy(authenticatedUsername);
        Ticket saved = ticketRepository.save(ticket);

        recordHistory(saved, "CATEGORY_CHANGED", previousName, category.getName(), null, supervisor, now);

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

        User supervisor = requireSupervisor(authenticatedUsername);
        Ticket ticket = requireDeptScopedTicket(ticketId, supervisor);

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
        // status + resolvedAt are set above, so this now computes COMPLETED_WITHIN_SLA /
        // COMPLETED_AFTER_BREACH rather than an in-flight WITHIN_SLA/AT_RISK/BREACHED state.
        slaService.refresh(ticket);
        Ticket saved = ticketRepository.save(ticket);

        recordHistory(saved, "TICKET_RESOLVED", previous.name(), TicketStatus.RESOLVED.name(), details, supervisor, now);

        notificationService.notifyUser(saved.getUserId(), NotificationType.TICKET_RESOLVED, saved.getTicketId(),
                "Complaint Resolved",
                "Your complaint " + saved.getTicketId() + " has been marked as resolved. Please confirm the resolution.");

        return toDetails(saved);
    }

    // ------------------------------------------------------------------------------------

    private User requireSupervisor(String authenticatedUsername) {
        User user = userRepository.findByUsername(authenticatedUsername)
                .orElseThrow(() -> new TicketValidationException("Authenticated user could not be resolved"));
        if (user.getRole() != Role.SUPERVISOR) {
            // Deliberately generic and not "403 you're not a supervisor" - this service is only
            // ever reached via an endpoint already gated to ROLE_SUPERVISOR at the security
            // filter layer, so getting here with a different role is unexpected. The service
            // layer check exists as defense in depth, not the primary control.
            throw new TicketAccessException("Not authorized for supervisor operations");
        }
        // An all-departments test-scope account intentionally has no single department to require.
        if (!user.isAllDepartmentsAccess() && !StringUtils.hasText(user.getDepartmentId())) {
            throw new TicketValidationException("Supervisor has no assigned department");
        }
        return user;
    }

    /**
     * Central department-scope check reused by every read/write operation on a specific ticket.
     * A malformed ticket ID is a validation error; a well-formed ticket ID that either does not
     * exist or belongs to a different department is rejected with the SAME generic message, so a
     * caller cannot use response differences to probe for another department's ticket.
     */
    private Ticket requireDeptScopedTicket(String ticketId, User supervisor) {
        if (ticketId == null || !TICKET_ID_PATTERN.matcher(ticketId).matches()) {
            throw new TicketValidationException("Invalid ticket ID format");
        }

        Ticket ticket = ticketRepository.findByTicketId(ticketId)
                .orElseThrow(() -> new TicketAccessException("Ticket not found"));

        // An all-departments test-scope account is in-scope for every ticket by design; every
        // normal supervisor still goes through the exact same single-department equality check.
        if (!supervisor.isAllDepartmentsAccess() && !supervisor.getDepartmentId().equals(ticket.getDepartmentId())) {
            log.warn("Supervisor '{}' (dept {}) attempted to access ticket {} in department {}",
                    supervisor.getUsername(), supervisor.getDepartmentId(), ticketId, ticket.getDepartmentId());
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

    private SupervisorTicketSummaryResponse refreshAndSummarize(Ticket ticket) {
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
