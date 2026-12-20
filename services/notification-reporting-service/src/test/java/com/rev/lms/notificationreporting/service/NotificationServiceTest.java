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
import java.util.List;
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
    private com.rev.lms.notificationreporting.repository.NotificationAudienceRepository audiences;
    private NotificationDirectoryClient directory;

    @BeforeEach
    void setUp() {
        notifications = mock(NotificationRepository.class);
        recipients = mock(NotificationRecipientRepository.class);
        outbox = mock(OutboxEventRepository.class);
        audiences = mock(com.rev.lms.notificationreporting.repository.NotificationAudienceRepository.class);
        directory = mock(NotificationDirectoryClient.class);
        service = new NotificationService(notifications, recipients, outbox, audiences, directory);
    }

    @Test
    void teacherCannotCreateSystemNotificationType() {
        var request = new CreateNotificationRequest("Grade", "Body", NotificationType.ENROLLMENT,
                Audience.USER, 7, null, null);

        var error = assertThrows(ResponseStatusException.class,
                () -> service.create(request, 11, false, true, "token"));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(notifications, recipients);
    }

    @Test
    void userAudienceCreatesNotificationAndRecipient() {
        var request = new CreateNotificationRequest("Reminder", "Body", NotificationType.REMINDER,
                Audience.USER, 7, null, null);

        when(directory.exists(7,"token")).thenReturn(true);
        when(directory.manageableCourses("token")).thenReturn(List.of(new NotificationDirectoryClient.Course(8,11,"PUBLISHED")));
        when(audiences.members(8)).thenReturn(List.of(7));
        var result = service.create(request, 11, false, true, "token");

        assertEquals(1, result.recipientCount());
        verify(notifications).save(any(Notification.class));
        verify(recipients).saveAll(any());
    }

    @Test
    void classAudienceResolvesExistingLocalRecipients() {
        var request = new CreateNotificationRequest("Reminder", "Body", NotificationType.REMINDER,
                Audience.CLASS, null, 8, null);
        when(audiences.members(8)).thenReturn(List.of(31,32));
        when(directory.course(8,"token")).thenReturn(new NotificationDirectoryClient.Course(8,11,"PUBLISHED"));

        var result = service.create(request, 11, false, true, "token");

        assertEquals(2, result.recipientCount());
        verify(audiences).members(8);
    }

    @Test
    void roleAudienceResolvesExistingLocalRecipients() {
        var request = new CreateNotificationRequest("Reminder", "Body", NotificationType.REMINDER,
                Audience.ROLE, null, null, "student");
        when(directory.people("token")).thenReturn(List.of(new NotificationDirectoryClient.Person(31,"STUDENT"),new NotificationDirectoryClient.Person(32,"STUDENT"),new NotificationDirectoryClient.Person(11,"TEACHER")));

        var result = service.create(request, 11, true, false, "token");

        assertEquals(2, result.recipientCount());
        verify(directory).people("token");
    }

    @Test
    void allAudienceResolvesExistingLocalRecipients() {
        var request = new CreateNotificationRequest("Reminder", "Body", NotificationType.REMINDER,
                Audience.ALL, null, null, null);
        when(directory.people("token")).thenReturn(List.of(new NotificationDirectoryClient.Person(31,"STUDENT"),new NotificationDirectoryClient.Person(32,"STUDENT"),new NotificationDirectoryClient.Person(33,"STUDENT")));

        var result = service.create(request, 11, true, false, "token");

        assertEquals(3, result.recipientCount());
        verify(directory).people("token");
    }

    @Test
    void markReadCreatesOutboxEvent() {
        var notification = new Notification("Title", "Body", NotificationType.REMINDER, Audience.USER, 11);
        var recipient = new NotificationRecipient(notification, 7);
        when(recipients.findByNotificationIdAndUserId(3, 7)).thenReturn(Optional.of(recipient));

        service.markRead(3, 7);

        verify(recipients).save(recipient);
        verify(outbox).save(any());
    }

    @Test void refusesUnownedClassAndUnknownUser() {
        when(directory.course(8,"token")).thenReturn(new NotificationDirectoryClient.Course(8,12,"PUBLISHED"));
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.create(
            new CreateNotificationRequest("Title","Body",NotificationType.REMINDER,Audience.CLASS,null,8,null),
            11,false,true,"token")).getStatusCode().value());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.create(
            new CreateNotificationRequest("Title","Body",NotificationType.REMINDER,Audience.USER,7,null,null),
            11,true,false,"token")).getStatusCode().value());
    }
    @Test void readIsIdempotentAndDoesNotEmitDuplicateEvents() {
        var recipient=new NotificationRecipient(new Notification("Title","Body",NotificationType.REMINDER,Audience.USER,11),7);
        when(recipients.findByNotificationIdAndUserId(3,7)).thenReturn(Optional.of(recipient));
        service.markRead(3,7); service.markRead(3,7);
        verify(outbox,org.mockito.Mockito.times(1)).save(any());
    }
}
