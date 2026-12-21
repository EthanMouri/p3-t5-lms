package com.rev.lms.notificationreporting.domain;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
class NotificationPersistenceContractTest {
    @Test void lifecyclePreservesOriginalTimestampAndUserReadState() {
        var n=new Notification();n.onCreate();assertNotNull(n.getCreatedAt());
        Instant created=n.getCreatedAt();n.onCreate();assertEquals(created,n.getCreatedAt());
        var recipient=new NotificationRecipient();assertNull(recipient.getId());assertFalse(recipient.isRead());
        recipient.markRead();Instant read=recipient.getReadAt();recipient.markRead();assertEquals(read,recipient.getReadAt());
        var event=new ProcessedEvent("event","notification");event.onCreate();
        Object at=ReflectionTestUtils.getField(event,"processedAt");assertNotNull(at);event.onCreate();assertEquals(at,ReflectionTestUtils.getField(event,"processedAt"));
        assertNotNull(new ProcessedEvent());assertNotNull(new OutboxEvent());
        var id=new ProcessedEventKey("event","notification");assertEquals(id,id);assertEquals(id,new ProcessedEventKey("event","notification"));
        assertEquals(id.hashCode(),new ProcessedEventKey("event","notification").hashCode());
        assertNotEquals(id,new ProcessedEventKey("other","notification"));assertNotEquals(id,new ProcessedEventKey("event","other"));assertNotEquals(id,"other");
        var blank=new ProcessedEventKey();blank.eventId="event";blank.consumerName="notification";assertEquals(id,blank);
        var snapshot=new ReportSnapshot("enrollments","559");assertNotNull(snapshot.getId());assertEquals("enrollments",snapshot.getMetricName());assertEquals("559",snapshot.getMetricValue());assertNotNull(snapshot.getCapturedAt());
        assertNull(new ReportSnapshot().getId());
    }
}
