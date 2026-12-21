package com.rev.lms.notificationreporting.kafka;
import com.rev.lms.notificationreporting.domain.*;
import com.rev.lms.notificationreporting.repository.*;
import com.rev.lms.notificationreporting.service.NotificationService;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.ContainerProperties;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class NotificationEventValidationTest {
    private final ObjectMapper json=new ObjectMapper();
    private final ProcessedEventRepository processed=mock(ProcessedEventRepository.class);
    private final NotificationService notifications=mock(NotificationService.class);
    private final NotificationAudienceRepository audiences=mock(NotificationAudienceRepository.class);
    private final NotificationEventListener listener=new NotificationEventListener(json,processed,notifications,audiences);
    private String event(String type,String payload) {
        return "{\"eventId\":\""+UUID.randomUUID()+"\",\"eventType\":\""+type+"\",\"schemaVersion\":1,\"occurredAt\":\"2026-01-01T00:00:00Z\",\"payload\":"+payload+"}";
    }
    @Test void completionsAndAliasesUpdateProjectionWithoutDuplicateNotices() {
        listener.consume(event("EnrollmentCompleted","{\"studentId\":31,\"classId\":2}"));verify(audiences).confirm(2,31);verifyNoInteractions(notifications);
        listener.consume(event("GradePosted","{\"learnerId\":null,\"userId\":31}"));
        verify(notifications).createSystemNotification(eq(31),eq(NotificationType.ASSESSMENT_SCORE),eq("Grade Posted"),anyString(),anyString());
        // Mockito returns zero for an unstubbed Integer; the real repository
        // returns null when no teacher owns the course.
        when(audiences.owner(2)).thenReturn(null);
        listener.consume(event("ReviewCreated","{\"courseId\":2}"));verify(audiences).owner(2);
        verify(notifications,times(1)).createSystemNotification(anyInt(),any(),anyString(),anyString(),anyString());
        verify(processed,times(3)).save(any());
    }
    @Test void malformedEventsDoNotMutateDatabase() {
        String event=event("EnrollmentConfirmed","{\"learnerId\":31,\"courseId\":2}");
        for(String bad:List.of(event.replace("\"schemaVersion\":1","\"schemaVersion\":2"),event.replace("\"eventType\":\"EnrollmentConfirmed\"","\"eventType\":\"\""),
            event("EnrollmentConfirmed","null"),event("EnrollmentConfirmed","{}"),event("EnrollmentConfirmed","{\"learnerId\":0,\"courseId\":2}"))) {
            assertThrows(IllegalArgumentException.class,()->listener.consume(bad));
        }
        verifyNoInteractions(notifications);verify(audiences,never()).confirm(anyInt(),anyInt());verify(processed,never()).save(any());
    }
    @Test void deadLetterConfigurationUsesRecordAcknowledgement() {
        var factory=new NotificationKafkaConfiguration().notificationKafkaListenerContainerFactory(mock(ConsumerFactory.class),mock(KafkaTemplate.class));
        assertEquals(ContainerProperties.AckMode.RECORD,factory.getContainerProperties().getAckMode());
    }
}
