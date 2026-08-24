package com.example.demo.web;

import com.example.demo.exception.TicketAccessException;
import com.example.demo.model.Notification;
import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.NotificationService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.RequestScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

/**
 * Backs the notification center page for all three roles (user/supervisor/admin each have their
 * own thin xhtml page pointing at this one bean) - the data and rules are identical regardless of
 * role: only the authenticated caller's own notifications, never a client-supplied userId. Which
 * ticket-details page a notification links to is decided by each role's own xhtml page, not here.
 */
@Named
@RequestScoped
public class NotificationsBean {

    @Inject
    private NotificationService notificationService;

    @Inject
    private UserRepository userRepository;

    private List<Notification> notifications;
    private long unreadCount;

    @PostConstruct
    public void init() {
        refresh();
    }

    public void markRead(String notificationId) {
        try {
            notificationService.markRead(notificationId, currentUser().getId());
            refresh();
        } catch (TicketAccessException ex) {
            addError(ex.getMessage());
        }
    }

    public void markAllRead() {
        notificationService.markAllRead(currentUser().getId());
        refresh();
    }

    private void refresh() {
        String userId = currentUser().getId();
        notifications = notificationService.getForUser(userId);
        unreadCount = notificationService.countUnread(userId);
    }

    private User currentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user could not be resolved"));
    }

    private void addError(String detail) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, "Action failed", detail));
    }

    public List<Notification> getNotifications() {
        return notifications;
    }

    public long getUnreadCount() {
        return unreadCount;
    }
}
