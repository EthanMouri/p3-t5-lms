package com.rev.lms.content.events;
import com.rev.lms.content.repository.ContentOutboxRepository.PendingEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ContentPublisherContractTest {
    @Test void courseListenerPassesOriginalKeyAndEnvelope(){
        var processor=mock(CourseEventProcessor.class);
        new CourseEventListener(processor).receive(new ConsumerRecord<>("course",0,0L,"2","{}"));
        verify(processor).process("2","{}");
    }
    @Test void publicationRequiresAcknowledgementAndPreservesInterruption()throws Exception{
        @SuppressWarnings("unchecked") KafkaTemplate<String,String> kafka=mock(KafkaTemplate.class);
        var publisher=new ContentEventPublisher(kafka,"content-test");
        var event=new PendingEvent("id","31","{}");
        when(kafka.send("content-test","31","{}")).thenReturn(CompletableFuture.completedFuture(null),CompletableFuture.failedFuture(new IllegalStateException("broker unavailable")));
        publisher.publish(event);
        assertThrows(IllegalStateException.class,()->publisher.publish(event));
        @SuppressWarnings("unchecked") CompletableFuture<SendResult<String,String>> future=mock(CompletableFuture.class);
        when(future.get(15,TimeUnit.SECONDS)).thenThrow(new InterruptedException());
        when(kafka.send("content-test","31","{}")).thenReturn(future);
        try{assertThrows(IllegalStateException.class,()->publisher.publish(event));assertTrue(Thread.currentThread().isInterrupted());}
        finally{Thread.interrupted();}
    }
}
