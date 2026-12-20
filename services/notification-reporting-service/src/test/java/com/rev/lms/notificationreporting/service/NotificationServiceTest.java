package com.rev.lms.notificationreporting.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.rev.lms.notificationreporting.domain.Audience;
import com.rev.lms.notificationreporting.domain.Notification;
import com.rev.lms.notificationreporting.domain.NotificationRecipient;
import com.rev.lms.notificationreporting.domain.NotificationType;
import com.rev.lms.notificationreporting.dto.CreateNotificationRequest;
import com.rev.lms.notificationreporting.repository.NotificationRecipientRepository;
import com.rev.lms.notificationreporting.repository.NotificationRepository;
import com.rev.lms.notificationreporting.repository.OutboxEventRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class NotificationServiceTest {
    private NotificationRepository notifications;
    private NotificationRecipientRepository recipients;
    private OutboxEventRepository outbox;
    private NotificationService service;

    @BeforeEach
    void setUp() {
        notifications = mock(NotificationRepository.class);
        recipients = mock(NotificationRecipientRepository.class);
        outbox = mock(OutboxEventRepository.class);
        service = new NotificationService(notifications, recipients, outbox);
    }

    @Test
    void teacherCannotCreateSystemNotificationType() {
        var request = new CreateNotificationRequest("Grade", "Body", NotificationType.ENROLLMENT,
                Audience.USER, 7, null, null);

        var error = assertThrows(ResponseStatusException.class,
                () -> service.create(request, 11, false, true));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(notifications, recipients);
    }

    @Test
    void userAudienceCreatesNotificationAndRecipient() {
        var request = new CreateNotificationRequest("Reminder", "Body", NotificationType.REMINDER,
                Audience.USER, 7, null, null);

        var result = service.create(request, 11, false, true);

        assertEquals(1, result.recipientCount());
        verify(notifications).save(any(Notification.class));
        verify(recipients).saveAll(any());
    }

    @Test
    void markReadCreatesOutboxEvent() {
        var notification = new Notification("Title", "Body", NotificationType.REMINDER, Audience.USER, 11);
        var recipient = new NotificationRecipient(notification, 7);
        when(recipients.findByNotificationIdAndUserId(3, 7)).thenReturn(Optional.of(recipient));

        service.markRead(3, 7);

        verify(outbox).save(any());
    }
}
