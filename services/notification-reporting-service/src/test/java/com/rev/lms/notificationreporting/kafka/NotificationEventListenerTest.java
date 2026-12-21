package com.rev.lms.notificationreporting.kafka;
import com.rev.lms.notificationreporting.repository.*;
import com.rev.lms.notificationreporting.service.*;
import com.rev.lms.notificationreporting.domain.*;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class NotificationEventListenerTest {
    @Test void noticesAndProjectionAreDrivenByCanonicalEvents() {
        var processed=mock(ProcessedEventRepository.class);
        var notifications=mock(NotificationService.class);
        var audiences=mock(NotificationAudienceRepository.class);
        var listener=new NotificationEventListener(new ObjectMapper(),processed,notifications,audiences);
        String id=UUID.randomUUID().toString();
        String payload = new ObjectMapper().writeValueAsString(Map.of("courseId",2,"learnerId",31,"teacherId",11));
        listener.consume(event(id,"enrollmentConfirmed",payload));
        verify(audiences).confirm(2,31);
        verify(notifications).createSystemNotification(eq(31),eq(NotificationType.ENROLLMENT),anyString(),anyString(),eq(id));
        when(processed.existsByEventIdAndConsumerName(id,"notification-reporting")).thenReturn(true);
        listener.consume(event(id,"enrollmentConfirmed",payload));
        verify(audiences,times(1)).confirm(2,31);
        listener.consume(event(UUID.randomUUID().toString(),"EnrollmentRejected",payload));
        verify(audiences).reject(2,31);
        listener.consume(event(UUID.randomUUID().toString(),"CoursePublished",payload));
        verify(audiences).recordCourse(2,11);
        when(audiences.members(2)).thenReturn(List.of(31,32));
        listener.consume(event(UUID.randomUUID().toString(),"CourseArchived",payload));
        when(audiences.owner(2)).thenReturn(11);
        listener.consume(event(UUID.randomUUID().toString(),"ReviewCreated",payload));
        verify(notifications).createSystemNotification(eq(11),eq(NotificationType.COURSE_UPDATE),anyString(),anyString(),anyString());
        listener.consume(event(UUID.randomUUID().toString(),"AssessmentGraded",payload));
        listener.consume(event(UUID.randomUUID().toString(),"CourseCompleted",payload));
        String reversal=UUID.randomUUID().toString();
        listener.consume(event(reversal,"CourseCompletionRevoked",payload));
        verify(notifications).createSystemNotification(eq(31),eq(NotificationType.COURSE_UPDATE),eq("Course Progress Updated"),anyString(),eq(reversal));
        listener.consume(event(UUID.randomUUID().toString(),"CourseRequirementsChanged",payload));
        listener.consume(event(UUID.randomUUID().toString(),"EnrollmentCompletionRevoked",payload));
        listener.consume(event(UUID.randomUUID().toString(),"Unknown",payload));
        assertThrows(IllegalArgumentException.class,()->listener.consume(event(UUID.randomUUID().toString(),"EnrollmentConfirmed","{}")));
    }
    private String event(String id,String type,String payload) {
        var json = new ObjectMapper();
        return json.writeValueAsString(Map.of("eventId",id,"eventType",type,"schemaVersion",1,"occurredAt","2026-01-01T00:00:00Z","payload",json.readTree(payload)));
    }
}
