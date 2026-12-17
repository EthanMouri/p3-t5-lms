package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.rev.lms_backend.dto.CreateNotifRequest;
import com.rev.lms_backend.enums.Audience;
import com.rev.lms_backend.enums.NotificationType;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.NotifRecipient;
import com.rev.lms_backend.model.Notification;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.NotifRecipientRepository;
import com.rev.lms_backend.repository.NotifRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class NotifServiceTest {

    private final NotifRepository notifications = org.mockito.Mockito.mock(NotifRepository.class);
    private final NotifRecipientRepository recipients =
            org.mockito.Mockito.mock(NotifRecipientRepository.class);
    private final RecipientDirectory directory = org.mockito.Mockito.mock(RecipientDirectory.class);
    private final NotifService service = new NotifService(notifications, recipients, directory);

    @BeforeEach
    void resetMocks() {
        org.mockito.Mockito.reset(notifications, recipients, directory);
    }

    @Test
    void gradePostedSavesPrivateNotificationAndRecipient() {
        service.notifyGradePosted(7, "Final", 9, 10);

        var saved = org.mockito.ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        assertEquals("Grade Posted: Final", saved.getValue().getTitle());
        assertEquals("You scored 9 / 10 (90%) on Final", saved.getValue().getMessage());
        assertEquals(NotificationType.ASSESSMENT_SCORE, saved.getValue().getType());
        assertEquals(Audience.USER, saved.getValue().getAudience());
        assertEquals(7, saved.getValue().getTargetUserId());
        verify(recipients).save(any(NotifRecipient.class));
    }

    @Test
    void gradeWithNonpositiveTotalUsesZeroPercent() {
        service.notifyGradePosted(7, "Final", 9, 0);

        var saved = org.mockito.ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        assertTrue(saved.getValue().getMessage().contains("(0%)"));
    }

    @Test
    void studentCannotCreateNotifications() {
        var error = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.ALL, NotificationType.ANNOUNCEMENT,
                        null, null, null), user(Roles.STUDENT)));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(directory, notifications, recipients);
    }

    @Test
    void systemNotificationTypesCannotBeCreatedManually() {
        var error = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.ALL, NotificationType.ENROLLMENT,
                        null, null, null), user(Roles.ADMIN)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(directory, notifications, recipients);
    }

    @Test
    void teacherCanNotifyAnEnrolledStudent() {
        Users teacher = user(Roles.TEACHER);
        when(directory.userExists(9)).thenReturn(true);
        when(directory.isStudentOfTeacher(11, 9)).thenReturn(true);

        var result = service.create(request(Audience.USER, NotificationType.ANNOUNCEMENT,
                9, null, null, "  Update  ", "  Hello  "), teacher);

        assertEquals(1, result.recipientCount());
        var saved = org.mockito.ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        assertEquals("Update", saved.getValue().getTitle());
        assertEquals("Hello", saved.getValue().getMessage());
        assertEquals(9, saved.getValue().getTargetUserId());
        verify(recipients).saveAll(anyList());
    }

    @Test
    void userAudienceRequiresAnExistingUserAndTeacherRelationship() {
        var missing = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.USER, NotificationType.REMINDER,
                        null, null, null), user(Roles.ADMIN)));
        assertEquals(HttpStatus.BAD_REQUEST, missing.getStatusCode());

        when(directory.userExists(9)).thenReturn(false);
        var unknown = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.USER, NotificationType.REMINDER,
                        9, null, null), user(Roles.ADMIN)));
        assertEquals(HttpStatus.NOT_FOUND, unknown.getStatusCode());

        when(directory.userExists(9)).thenReturn(true);
        when(directory.isStudentOfTeacher(11, 9)).thenReturn(false);
        var forbidden = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.USER, NotificationType.REMINDER,
                        9, null, null), user(Roles.TEACHER)));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        verify(notifications, never()).save(any(Notification.class));
    }

    @Test
    void teacherCanNotifyStudentsInAClassTheyTeach() {
        when(directory.classExists(3)).thenReturn(true);
        when(directory.isTeacherOfClass(11, 3)).thenReturn(true);
        when(directory.studentsInClass(3)).thenReturn(List.of(9, 10));

        var result = service.create(request(Audience.CLASS, NotificationType.COURSE_UPDATE,
                null, 3, null), user(Roles.TEACHER));

        assertEquals(2, result.recipientCount());
        verify(notifications).save(any(Notification.class));
        verify(recipients).saveAll(anyList());
    }

    @Test
    void classAudienceValidatesClassAndTeacherOwnership() {
        var missing = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.CLASS, NotificationType.ANNOUNCEMENT,
                        null, null, null), user(Roles.ADMIN)));
        assertEquals(HttpStatus.BAD_REQUEST, missing.getStatusCode());

        when(directory.classExists(3)).thenReturn(false);
        var unknown = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.CLASS, NotificationType.ANNOUNCEMENT,
                        null, 3, null), user(Roles.ADMIN)));
        assertEquals(HttpStatus.NOT_FOUND, unknown.getStatusCode());

        when(directory.classExists(3)).thenReturn(true);
        when(directory.isTeacherOfClass(11, 3)).thenReturn(false);
        var forbidden = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.CLASS, NotificationType.ANNOUNCEMENT,
                        null, 3, null), user(Roles.TEACHER)));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        verify(notifications, never()).save(any(Notification.class));
    }

    @Test
    void classWithNoStudentsIsRejectedBeforePersisting() {
        when(directory.classExists(3)).thenReturn(true);
        when(directory.studentsInClass(3)).thenReturn(List.of());

        var error = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.CLASS, NotificationType.ANNOUNCEMENT,
                        null, 3, null), user(Roles.ADMIN)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(notifications, never()).save(any(Notification.class));
    }

    @Test
    void adminCanNotifyARoleCaseInsensitively() {
        when(directory.usersWithRole(Roles.STUDENT)).thenReturn(List.of(9));

        var result = service.create(request(Audience.ROLE, NotificationType.ANNOUNCEMENT,
                null, null, "student"), user(Roles.ADMIN));

        assertEquals(1, result.recipientCount());
        verify(directory).usersWithRole(Roles.STUDENT);
        verify(notifications).save(any(Notification.class));
    }

    @Test
    void roleAudienceRequiresAnAdminAndAValidRole() {
        var forbidden = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.ROLE, NotificationType.ANNOUNCEMENT,
                        null, null, "STUDENT"), user(Roles.TEACHER)));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        var missing = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.ROLE, NotificationType.ANNOUNCEMENT,
                        null, null, null), user(Roles.ADMIN)));
        assertEquals(HttpStatus.BAD_REQUEST, missing.getStatusCode());

        var invalid = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.ROLE, NotificationType.ANNOUNCEMENT,
                        null, null, "UNKNOWN"), user(Roles.ADMIN)));
        assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());
        verify(notifications, never()).save(any(Notification.class));
    }

    @Test
    void onlyAdminsCanNotifyEveryone() {
        when(directory.allUsers()).thenReturn(List.of(9, 10));
        var forbidden = assertThrows(ResponseStatusException.class,
                () -> service.create(request(Audience.ALL, NotificationType.ANNOUNCEMENT,
                        null, null, null), user(Roles.TEACHER)));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        var result = service.create(request(Audience.ALL, NotificationType.ANNOUNCEMENT,
                null, null, null), user(Roles.ADMIN));

        assertEquals(2, result.recipientCount());
        verify(directory).allUsers();
        verify(notifications).save(any(Notification.class));
    }

    @Test
    void inboxUnreadCountAndMarkAllReadDelegateForCurrentUser() {
        Users user = user(Roles.STUDENT);
        Notification notification =
                new Notification("Title", "Message", NotificationType.REMINDER, Audience.USER, 11);
        NotifRecipient recipient = new NotifRecipient(notification, 11);
        when(recipients.findInbox(11)).thenReturn(List.of(recipient));
        when(recipients.countByUserIdAndReadAtIsNull(11)).thenReturn(1L);
        when(recipients.markAllRead(eq(11), any(Instant.class))).thenReturn(1);

        var inbox = service.inbox(user);

        assertEquals(1, inbox.size());
        assertFalse(inbox.getFirst().read());
        assertEquals(1L, service.unreadCount(user));
        assertEquals(1, service.markAllRead(user));
        verify(recipients).findInbox(11);
        verify(recipients).countByUserIdAndReadAtIsNull(11);
        verify(recipients).markAllRead(eq(11), any(Instant.class));
    }

    @Test
    void markReadOnlyUpdatesTheCurrentUsersNotification() {
        Users user = user(Roles.STUDENT);
        Notification notification =
                new Notification("Title", "Message", NotificationType.REMINDER, Audience.USER, 11);
        NotifRecipient recipient = new NotifRecipient(notification, 11);
        when(recipients.findByNotificationIdAndUserId(4, 11))
                .thenReturn(Optional.of(recipient));

        service.markRead(4, user);

        assertTrue(recipient.isRead());
        assertNotNull(recipient.getReadAt());
        var error = assertThrows(ResponseStatusException.class,
                () -> service.markRead(5, user));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void sentNotificationsRequireManagerRoleAndIncludeDeliveryCounts() {
        var forbidden = assertThrows(ResponseStatusException.class,
                () -> service.sent(user(Roles.STUDENT)));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        Notification notification =
                new Notification("Title", "Message", NotificationType.ANNOUNCEMENT,
                        Audience.ALL, 11);
        when(notifications.findByCreatedByOrderByCreatedAtDesc(11))
                .thenReturn(List.of(notification));
        when(recipients.countByNotificationId(null)).thenReturn(4L);
        when(recipients.countByNotificationIdAndReadAtIsNull(null)).thenReturn(2L);

        var sent = service.sent(user(Roles.TEACHER));

        assertEquals(1, sent.size());
        assertEquals(4L, sent.getFirst().recipientCount());
        assertEquals(2L, sent.getFirst().readCount());
    }

    @Test
    void deleteRequiresOwnershipOrAdminAndRemovesRecipientCopiesFirst() {
        Notification notification =
                new Notification("Title", "Message", NotificationType.ANNOUNCEMENT,
                        Audience.ALL, 12);
        when(notifications.findById(4)).thenReturn(Optional.of(notification));

        var missing = assertThrows(ResponseStatusException.class,
                () -> service.delete(5, user(Roles.ADMIN)));
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());

        var forbidden = assertThrows(ResponseStatusException.class,
                () -> service.delete(4, user(Roles.TEACHER)));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        service.delete(4, user(Roles.ADMIN));

        org.mockito.InOrder order =
                org.mockito.Mockito.inOrder(recipients, notifications);
        order.verify(recipients).deleteByNotificationId(4);
        order.verify(notifications).delete(notification);
    }

    @Test
    void creatorCanDeleteTheirOwnNotification() {
        Notification notification =
                new Notification("Title", "Message", NotificationType.ANNOUNCEMENT,
                        Audience.ALL, 11);
        when(notifications.findById(4)).thenReturn(Optional.of(notification));

        service.delete(4, user(Roles.TEACHER));

        verify(recipients).deleteByNotificationId(4);
        verify(notifications).delete(notification);
    }

    private static CreateNotifRequest request(
            Audience audience, NotificationType type, Integer user, Integer clazz, String role) {
        return request(audience, type, user, clazz, role, "Title", "Message");
    }

    private static CreateNotifRequest request(
            Audience audience, NotificationType type, Integer user, Integer clazz, String role,
            String title, String message) {
        return new CreateNotifRequest(title, message, type, audience, user, clazz, role);
    }

    private static Users user(Roles role) {
        Users user = new Users();
        user.setUserId(11);
        user.setRoles(role);
        return user;
    }
}
