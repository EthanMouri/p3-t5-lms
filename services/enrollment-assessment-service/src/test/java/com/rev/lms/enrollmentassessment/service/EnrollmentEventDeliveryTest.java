package com.rev.lms.enrollmentassessment.service;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.slf4j.MDC;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class EnrollmentEventDeliveryTest {
    final JdbcTemplate jdbc=mock(JdbcTemplate.class);
    @SuppressWarnings("unchecked") final KafkaTemplate<String,String> kafka=mock(KafkaTemplate.class);
    final ObjectMapper json=new ObjectMapper();
    final EnrollmentEvents events=new EnrollmentEvents(jdbc,kafka,json);
    @Test void emitsEnvelopeAndRetainsCorrelation(){
        MDC.put("traceId","trace-test");
        try{events.emit("EnrollmentConfirmed","31",Map.of("courseId",2));}finally{MDC.remove("traceId");}
        var id=org.mockito.ArgumentCaptor.forClass(String.class);var body=org.mockito.ArgumentCaptor.forClass(String.class);
        verify(jdbc).update(startsWith("INSERT INTO outbox_events"),id.capture(),eq("Enrollment"),eq("31"),eq("EnrollmentConfirmed"),body.capture());
        var event=json.readTree(body.getValue());
        assertEquals(id.getValue(),event.path("eventId").asString());assertEquals("trace-test",event.path("traceId").asString());
        assertEquals(1,event.path("schemaVersion").asInt());assertEquals(2,event.path("payload").path("courseId").asInt());
        assertDoesNotThrow(()->UUID.fromString(id.getValue()));
    }
    Map<String,Object> row(String id,String type){return Map.of("event_id",id,"aggregate_id","31","event_type",type,"payload","{}");}
    @Test void routesEventsAndMarksOnlyAcknowledgedDelivery(){
        when(jdbc.queryForList(startsWith("SELECT event_id"))).thenReturn(List.of(row("a","ValidateCourse"),row("b","AssessmentGraded"),row("c","EnrollmentConfirmed")));
        when(kafka.send(anyString(),eq("31"),eq("{}"))).thenReturn(CompletableFuture.completedFuture(null));
        events.relay();
        verify(kafka).send("lms.saga.enrollment.commands","31","{}");verify(kafka).send("lms.assessment.events","31","{}");verify(kafka).send("lms.enrollment.events","31","{}");
        for(String id:List.of("a","b","c"))verify(jdbc).update(startsWith("UPDATE outbox_events"),eq(id));
    }
    @Test void unsuccessfulAndInterruptedDeliveryRemainPending()throws Exception {
        when(jdbc.queryForList(startsWith("SELECT event_id"))).thenReturn(List.of(row("a","EnrollmentConfirmed")));
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));
        assertThrows(IllegalStateException.class,events::relay);
        @SuppressWarnings("unchecked") CompletableFuture<SendResult<String,String>> future=mock(CompletableFuture.class);
        when(future.get(10,TimeUnit.SECONDS)).thenThrow(new InterruptedException());
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(future);
        try{assertThrows(IllegalStateException.class,events::relay);assertTrue(Thread.currentThread().isInterrupted());}
        finally{Thread.interrupted();}
        verify(jdbc,never()).update(startsWith("UPDATE outbox_events"),anyString());
    }
}
