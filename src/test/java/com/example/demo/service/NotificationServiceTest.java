package com.example.demo.service;

import com.example.demo.exception.TicketAccessException;
import com.example.demo.model.Notification;
import com.example.demo.model.User;
import com.example.demo.model.enums.NotificationType;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies notification creation carries the correct ticketId/recipient, and that markRead enforces
 * ownership server-side (a caller supplying someone else's userId must be rejected, never silently
 * a no-op that could be confused with success) - see NotificationService.markRead.
 */
@SpringBootTest
@ActiveProfiles("dev")
class NotificationServiceTest {

    private static final String SAMPLE_TICKET_ID = "HD-9999-000001";

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    private String createdNotificationId;

    @AfterEach
    void cleanup() {
        if (createdNotificationId != null) {
            notificationRepository.deleteById(createdNotificationId);
        }
    }

    @Test
    void notifyUserCreatesNotificationWithCorrectRecipientAndTicketId() {
        User user = requireUser("dev.user");

        notificationService.notifyUser(user.getId(), NotificationType.TICKET_CREATED, SAMPLE_TICKET_ID,
                "Ticket Created", "Your complaint " + SAMPLE_TICKET_ID + " has been created successfully.");

        List<Notification> notifications = notificationRepository.findByTicketId(SAMPLE_TICKET_ID);
        assertThat(notifications).hasSize(1);
        Notification notification = notifications.get(0);
        createdNotificationId = notification.getId();

        assertThat(notification.getUserId()).isEqualTo(user.getId());
        assertThat(notification.getTicketId()).isEqualTo(SAMPLE_TICKET_ID);
        assertThat(notification.getMessage()).contains(SAMPLE_TICKET_ID);
        assertThat(notification.isRead()).isFalse();
    }

    @Test
    void markReadRejectsAnotherUsersNotification() {
        User owner = requireUser("dev.user");
        User otherUser = requireUser("dev.supervisor");

        notificationService.notifyUser(owner.getId(), NotificationType.TICKET_CREATED, SAMPLE_TICKET_ID,
                "Ticket Created", "Your complaint " + SAMPLE_TICKET_ID + " has been created successfully.");
        Notification notification = notificationRepository.findByTicketId(SAMPLE_TICKET_ID).get(0);
        createdNotificationId = notification.getId();

        assertThatThrownBy(() -> notificationService.markRead(notification.getId(), otherUser.getId()))
                .isInstanceOf(TicketAccessException.class);

        Notification reloaded = notificationRepository.findById(notification.getId()).orElseThrow();
        assertThat(reloaded.isRead()).isFalse();
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("dev seed data missing user " + username));
    }
}
