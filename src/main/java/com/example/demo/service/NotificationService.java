package com.example.demo.service;

import com.example.demo.exception.TicketAccessException;
import com.example.demo.model.Notification;
import com.example.demo.model.Ticket;
import com.example.demo.model.enums.NotificationType;
import com.example.demo.model.enums.Role;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;

/**
 * Single, centralized place that creates and reads in-app notifications. Ticket-related services
 * (TicketService, SupervisorTicketService, SlaSchedulerService) call into this rather than saving
 * Notification documents themselves, so notification logic - who gets notified, message wording,
 * duplicate-recipient avoidance - exists in exactly one place.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    /**
     * Creates a single notification for one specific user. Best-effort, like TicketHistory writes
     * elsewhere in this codebase: a failed notification write must never roll back or fail the
     * primary ticket action that triggered it.
     */
    public void notifyUser(String userId, NotificationType type, String ticketId, String title, String message) {
        if (!StringUtils.hasText(userId)) {
            return;
        }
        try {
            Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setTicketId(ticketId);
            notification.setType(type);
            notification.setTitle(title);
            notification.setMessage(message);
            notification.setRead(false);
            notification.setCreatedAt(Instant.now());
            notificationRepository.save(notification);
        } catch (Exception ex) {
            log.error("Failed to create {} notification for user {}", type, userId, ex);
        }
    }

    /**
     * Notifies every active SUPERVISOR in a department - used when a ticket has no specific
     * assigned supervisor yet (e.g. a brand-new ticket) so the whole department's supervisory
     * scope is aware, without emailing every supervisor company-wide.
     */
    public void notifyDepartmentSupervisors(String departmentId, NotificationType type, String ticketId,
                                             String title, String message) {
        if (!StringUtils.hasText(departmentId)) {
            return;
        }
        userRepository.findByDepartmentId(departmentId).stream()
                .filter(u -> u.getRole() == Role.SUPERVISOR)
                .filter(user -> user.isActive())
                .forEach(u -> notifyUser(u.getId(), type, ticketId, title, message));
    }

    /** Escalation target above department supervisors - every active ADMIN account. */
    public void notifyAdmins(NotificationType type, String ticketId, String title, String message) {
        userRepository.findByRole(Role.ADMIN).stream()
                .filter(user -> user.isActive())
                .forEach(u -> notifyUser(u.getId(), type, ticketId, title, message));
    }

    /**
     * Notifies whichever supervisor actually owns this ticket, falling back to the whole
     * department's supervisors only if nobody has claimed it yet (e.g. still NEW).
     */
    public void notifyTicketSupervisors(Ticket ticket, NotificationType type, String title, String message) {
        if (StringUtils.hasText(ticket.getAssignedSupervisorId())) {
            notifyUser(ticket.getAssignedSupervisorId(), type, ticket.getTicketId(), title, message);
        } else {
            notifyDepartmentSupervisors(ticket.getDepartmentId(), type, ticket.getTicketId(), title, message);
        }
    }

    /**
     * Notifies whichever support staff are actually working this ticket (assigned technician and/
     * or assigned supervisor). Falls back to the department's supervisors only if the ticket has
     * no assignment at all yet, so at least someone is made aware.
     */
    public void notifyAssignedSupportStaff(Ticket ticket, NotificationType type, String title, String message) {
        boolean notifiedSomeone = false;
        if (StringUtils.hasText(ticket.getAssignedTechnicianId())) {
            notifyUser(ticket.getAssignedTechnicianId(), type, ticket.getTicketId(), title, message);
            notifiedSomeone = true;
        }
        if (StringUtils.hasText(ticket.getAssignedSupervisorId())) {
            notifyUser(ticket.getAssignedSupervisorId(), type, ticket.getTicketId(), title, message);
            notifiedSomeone = true;
        }
        if (!notifiedSomeone) {
            notifyDepartmentSupervisors(ticket.getDepartmentId(), type, ticket.getTicketId(), title, message);
        }
    }

    /** Every notification ever created for this user, most recent first. */
    public List<Notification> getForUser(String userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public long countUnread(String userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    /**
     * Marks one notification read - only if it actually belongs to {@code userId}. A caller
     * supplying someone else's notification id gets the same generic "not found" outcome as a
     * nonexistent id, so a client cannot use response differences to probe other users' data.
     */
    public void markRead(String notificationId, String userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .filter(n -> n.getUserId().equals(userId))
                .orElseThrow(() -> new TicketAccessException("Notification not found"));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            notificationRepository.save(notification);
        }
    }

    public void markAllRead(String userId) {
        List<Notification> unread = notificationRepository.findByUserIdAndReadFalse(userId);
        Instant now = Instant.now();
        for (Notification notification : unread) {
            notification.setRead(true);
            notification.setReadAt(now);
        }
        notificationRepository.saveAll(unread);
    }
}
