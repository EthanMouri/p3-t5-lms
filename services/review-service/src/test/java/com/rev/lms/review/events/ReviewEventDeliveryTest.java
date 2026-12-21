package com.rev.lms.review.events;
import com.rev.lms.review.model.*;
import com.rev.lms.review.repository.*;
import com.rev.lms.review.configuration.ReviewKafkaConfiguration;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;
import org.springframework.kafka.core.*;
import org.springframework.kafka.support.SendResult;
import org.springframework.kafka.listener.ContainerProperties;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ReviewEventDeliveryTest {
    @Test void repositoryCreatesOutboxAndPublisherWaitsForAcknowledgement() {
        var repository=mock(ReviewOutboxRepository.class);
        doCallRealMethod().when(repository).recordReviewCreated(any());
        var r=new Review();r.setUserId(31);r.setClassId(2);r.setRating(4);
        repository.recordReviewCreated(r);
        var captured=ArgumentCaptor.forClass(OutboxEvent.class);verify(repository).save(captured.capture());
        var event=captured.getValue();
        assertNotNull(UUID.fromString(event.getEventId()));assertEquals("COURSE",event.getAggregateType());
        assertEquals("2",event.getAggregateId());assertEquals("ReviewCreated",event.getEventType());assertEquals(OutboxStatus.NEW,event.getStatus());
        assertEquals(31,new ObjectMapper().readTree(event.getPayload()).path("learnerId").asInt());
        KafkaTemplate<String,String> kafka=mock(KafkaTemplate.class);
        when(kafka.send(eq("review-topic"),eq("2"),anyString())).thenReturn(CompletableFuture.completedFuture(null));
        var publisher=new ReviewEventPublisher(kafka,"review-topic");
        publisher.publish(event);
        var envelope=ArgumentCaptor.forClass(String.class);verify(kafka).send(eq("review-topic"),eq("2"),envelope.capture());
        var data=new ObjectMapper().readTree(envelope.getValue());
        assertEquals(event.getEventId(),data.path("eventId").asString());assertEquals(1,data.path("schemaVersion").asInt());
        assertTrue(data.path("traceId").asString().matches("[0-9a-f]{32}"));
        MDC.put("traceId","0123456789abcdef0123456789abcdef");
        try {publisher.publish(event);verify(kafka).send(eq("review-topic"),eq("2"),contains("0123456789abcdef0123456789abcdef"));
            MDC.put("traceId","invalid");publisher.publish(event);
        } finally {MDC.remove("traceId");}
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("offline")));
        assertThrows(IllegalStateException.class,()->publisher.publish(event));
        CompletableFuture<SendResult<String,String>> future=mock(CompletableFuture.class);
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(future);
        try {
            when(future.get(15,TimeUnit.SECONDS)).thenThrow(new TimeoutException());
            assertThrows(IllegalStateException.class,()->publisher.publish(event));
            doThrow(new InterruptedException()).when(future).get(15,TimeUnit.SECONDS);
            assertThrows(IllegalStateException.class,()->publisher.publish(event));assertTrue(Thread.currentThread().isInterrupted());
        } catch(Exception failure) {throw new AssertionError(failure);} finally {Thread.interrupted();}
    }
    @Test void relayLeavesFailedEventPendingAndMarksAcknowledgedEventSent() {
        var repository=mock(ReviewOutboxRepository.class);var publisher=mock(ReviewEventPublisher.class);
        var event=new OutboxEvent();var next=new OutboxEvent();
        when(repository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.NEW)).thenReturn(List.of(event,next));
        doThrow(new IllegalStateException("offline")).when(publisher).publish(event);
        var relay=new ReviewOutboxRelay(repository,publisher);relay.publishPending();
        assertEquals(OutboxStatus.NEW,event.getStatus());assertNull(event.getSentAt());verify(repository,never()).save(any());verify(publisher,never()).publish(next);
        doNothing().when(publisher).publish(event);relay.publishPending();
        assertEquals(OutboxStatus.SENT,event.getStatus());assertNotNull(event.getSentAt());verify(repository).save(event);verify(repository).save(next);
    }
    @Test void kafkaListenerForwardsRecordAndUsesRecordAcknowledgement() {
        var processor=mock(EnrollmentEventProcessor.class);
        new EnrollmentEventListener(processor).receive(new ConsumerRecord<>("topic",0,0,"31","message"));
        verify(processor).process("31","message");
        var factory=new ReviewKafkaConfiguration().reviewKafkaListenerContainerFactory(mock(ConsumerFactory.class),mock(KafkaTemplate.class));
        assertEquals(ContainerProperties.AckMode.RECORD,factory.getContainerProperties().getAckMode());
    }
}
