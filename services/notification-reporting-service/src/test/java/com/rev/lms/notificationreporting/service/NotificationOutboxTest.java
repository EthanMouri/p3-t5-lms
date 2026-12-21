package com.rev.lms.notificationreporting.service;
import com.rev.lms.notificationreporting.domain.OutboxEvent;
import com.rev.lms.notificationreporting.repository.OutboxEventRepository;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class NotificationOutboxTest {
    @Test void publishRequiresKafkaAcknowledgementAndKeepsFailedEventsPending() throws Exception {
        var repository=mock(OutboxEventRepository.class);
        KafkaTemplate<String,String> kafka=mock(KafkaTemplate.class);
        var json=new ObjectMapper();
        var event=new OutboxEvent("Notification","3","NotificationRead","{\"recipientId\":31}");
        when(repository.findTop100ByStatusOrderByCreatedAtAsc("NEW")).thenReturn(List.of(event));
        var publisher=new OutboxPublisher(repository,kafka,json,"notifications");
        CompletableFuture<SendResult<String,String>> future=mock(CompletableFuture.class);
        when(kafka.send(eq("notifications"),eq("3"),anyString())).thenReturn(future);
        when(future.get(15,TimeUnit.SECONDS)).thenThrow(new ExecutionException(new IllegalStateException("offline")));
        assertThrows(IllegalStateException.class,publisher::publish);assertEquals("NEW",event.getStatus());
        doThrow(new TimeoutException()).when(future).get(15,TimeUnit.SECONDS);
        assertThrows(IllegalStateException.class,publisher::publish);
        doThrow(new InterruptedException()).when(future).get(15,TimeUnit.SECONDS);
        try {assertThrows(IllegalStateException.class,publisher::publish);assertTrue(Thread.currentThread().isInterrupted());}
        finally {Thread.interrupted();}
        verify(repository,never()).save(any());
        doReturn(null).when(future).get(15,TimeUnit.SECONDS);publisher.publish();
        assertEquals("SENT",event.getStatus());verify(repository).save(event);
        var payload=ArgumentCaptor.forClass(String.class);verify(kafka,times(4)).send(eq("notifications"),eq("3"),payload.capture());
        var envelope=json.readTree(payload.getValue());assertEquals(event.getId().toString(),envelope.path("eventId").asString());
        assertEquals("NotificationRead",envelope.path("eventType").asString());assertEquals(31,envelope.path("payload").path("recipientId").asInt());
    }
}
