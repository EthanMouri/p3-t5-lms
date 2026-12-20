package com.rev.lms.notificationreporting.service;

import com.rev.lms.notificationreporting.domain.*;
import com.rev.lms.notificationreporting.dto.*;
import com.rev.lms.notificationreporting.repository.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class NotificationWorkflowTest {
    private final NotificationRepository notifications=mock(NotificationRepository.class);
    private final NotificationRecipientRepository recipients=mock(NotificationRecipientRepository.class);
    private final OutboxEventRepository outbox=mock(OutboxEventRepository.class);
    private final NotificationAudienceRepository audiences=mock(NotificationAudienceRepository.class);
    private final NotificationDirectoryClient directory=mock(NotificationDirectoryClient.class);
    private final NotificationService service=new NotificationService(notifications,recipients,outbox,audiences,directory);
    private CreateNotificationRequest request(Audience a,Integer user,Integer course,String role) {
        return new CreateNotificationRequest(" Title "," Body ",NotificationType.REMINDER,a,user,course,role);
    }
    private void status(int expected,Runnable call) {
        assertEquals(expected,assertThrows(ResponseStatusException.class,call::run).getStatusCode().value());
    }
    @Test void requiresValidAudienceAndAuthorizedSender() {
        status(403,()->service.create(request(Audience.ALL,null,null,null),31,false,false,"token"));
        status(400,()->service.create(new CreateNotificationRequest("Title","Body",NotificationType.ASSESSMENT_SCORE,Audience.USER,31,null,null),1,true,false,"token"));
        status(400,()->service.create(request(Audience.USER,null,null,null),1,true,false,"token"));
        status(400,()->service.create(request(Audience.CLASS,null,null,null),1,true,false,"token"));
        status(403,()->service.create(request(Audience.ROLE,null,null,"STUDENT"),11,false,true,"token"));
        status(403,()->service.create(request(Audience.ALL,null,null,null),11,false,true,"token"));
        for(String invalid:Arrays.asList(null," ","unknown")) {
            status(400,()->service.create(request(Audience.ROLE,null,null,invalid),1,true,false,"token"));
        }
        when(directory.exists(31,"token")).thenReturn(true);
        when(directory.manageableCourses("token")).thenReturn(List.of(new NotificationDirectoryClient.Course(2,12,"PUBLISHED"),new NotificationDirectoryClient.Course(3,11,"PUBLISHED")));
        when(audiences.members(3)).thenReturn(List.of(32));
        status(403,()->service.create(request(Audience.USER,31,null,null),11,false,true,"token"));
        verifyNoInteractions(notifications,recipients,outbox);
    }
    @Test void adminCanSendToAnyExistingUserAndClassAndRecordsActivity() {
        when(directory.exists(31,"token")).thenReturn(true);
        when(directory.course(2,"token")).thenReturn(new NotificationDirectoryClient.Course(2,11,"PUBLISHED"));
        when(audiences.members(2)).thenReturn(List.of(31,32,31));
        when(notifications.save(any(Notification.class))).thenAnswer(call->{
            Notification n=call.getArgument(0);ReflectionTestUtils.setField(n,"id",3);return n;
        });
        var direct=service.create(request(Audience.USER,31,null,null),1,true,false,"token");
        assertEquals(31,direct.targetUserId());assertEquals("Title",direct.title());assertEquals("Body",direct.message());assertEquals(1,direct.recipientCount());
        var group=service.create(request(Audience.CLASS,null,2,null),1,true,false,"token");
        assertEquals(2,group.targetClassId());assertEquals(2,group.recipientCount());
        verify(audiences,times(2)).recordActivity(anyString(),eq("NotificationCreated"),any(Instant.class),eq("3"),eq(1));
    }
    @Test void inboxSentReadAllAndDeletePreserveOwnership() {
        var notification=new Notification("Title","Body",NotificationType.REMINDER,Audience.USER,11);
        ReflectionTestUtils.setField(notification,"id",3);ReflectionTestUtils.setField(notification,"createdAt",Instant.parse("2026-01-01T00:00:00Z"));
        var recipient=new NotificationRecipient(notification,31);
        when(recipients.findInbox(31)).thenReturn(List.of(recipient));
        when(recipients.countByUserIdAndReadAtIsNull(31)).thenReturn(1L);
        var inbox=service.inbox(31).getFirst();assertEquals(3,inbox.id());assertFalse(inbox.read());assertEquals("Title",inbox.title());
        assertEquals(1,service.unreadCount(31).count());
        status(404,()->service.markRead(3,32));
        when(recipients.findByNotificationIdAndUserId(3,31)).thenReturn(Optional.of(recipient));
        when(recipients.findByUserIdAndReadAtIsNull(31)).thenReturn(List.of(recipient));
        assertEquals(1,service.markAllRead(31));assertTrue(service.inbox(31).getFirst().read());
        var readAt=recipient.getReadAt();recipient.markRead();assertEquals(readAt,recipient.getReadAt());assertEquals(31,recipient.getUserId());
        verify(outbox).save(any(OutboxEvent.class));
        when(notifications.findByCreatedByOrderByCreatedAtDesc(11)).thenReturn(List.of(notification));
        when(recipients.countByNotificationId(3)).thenReturn(2L);when(recipients.countByNotificationIdAndReadAtIsNotNull(3)).thenReturn(1L);
        var sent=service.sent(11).getFirst();assertEquals(2,sent.recipientCount());assertEquals(1,sent.readCount());
        status(404,()->service.delete(4,11,false));
        when(notifications.findById(3)).thenReturn(Optional.of(notification));
        status(403,()->service.delete(3,32,false));
        service.delete(3,11,false);service.delete(3,1,true);
        verify(recipients,times(2)).deleteByNotificationId(3);verify(notifications,times(2)).delete(notification);
    }
    @Test void systemNotificationsDeduplicateBySourceEvent() {
        when(notifications.existsBySourceEventId("duplicate")).thenReturn(true);
        service.createSystemNotification(31,NotificationType.ENROLLMENT,"Title","Body","duplicate");
        verify(notifications,never()).save(any());
        service.createSystemNotification(31,NotificationType.ENROLLMENT,"Title","Body","new");
        service.createSystemNotification(32,NotificationType.COURSE_UPDATE,"Title","Body",null);
        var saved=org.mockito.ArgumentCaptor.forClass(Notification.class);verify(notifications,times(2)).save(saved.capture());
        assertEquals("new",saved.getAllValues().getFirst().getSourceEventId());assertEquals(31,saved.getAllValues().getFirst().getTargetUserId());
        assertNull(saved.getValue().getSourceEventId());verify(recipients,times(2)).save(any());
    }
}
