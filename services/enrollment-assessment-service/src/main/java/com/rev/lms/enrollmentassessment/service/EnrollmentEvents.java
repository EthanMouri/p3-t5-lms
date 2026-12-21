package com.rev.lms.enrollmentassessment.service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
public class EnrollmentEvents {
    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String,String> kafka;
    private final ObjectMapper json;
    public EnrollmentEvents(JdbcTemplate jdbc,KafkaTemplate<String,String> kafka,ObjectMapper json){this.jdbc=jdbc;this.kafka=kafka;this.json=json;}
    public void emit(String type,String key,Map<String,?> payload){
        String id=UUID.randomUUID().toString();
        String trace=Optional.ofNullable(org.slf4j.MDC.get("traceId")).orElse(UUID.randomUUID().toString().replace("-",""));
        String body=json.writeValueAsString(Map.of("eventId",id,"eventType",type,"schemaVersion",1,"occurredAt",Instant.now().toString(),"traceId",trace,"payload",payload));
        jdbc.update("INSERT INTO outbox_events(event_id,aggregate_type,aggregate_id,event_type,payload) VALUES(?,?,?,?,?)",id,"Enrollment",key,type,body);
    }
    @Scheduled(fixedDelay=1000)
    @Transactional
    public void relay(){
        var rows=jdbc.queryForList("SELECT event_id,aggregate_id,event_type,payload FROM outbox_events WHERE status='NEW' ORDER BY created_at,event_id LIMIT 25 FOR UPDATE SKIP LOCKED");
        for(var row:rows){
            String type=(String)row.get("event_type");
            String topic=type.equals("ValidateCourse")?"lms.saga.enrollment.commands":type.startsWith("Assessment")?"lms.assessment.events":"lms.enrollment.events";
            try { kafka.send(topic,(String)row.get("aggregate_id"),(String)row.get("payload")).get(10,TimeUnit.SECONDS); }
            catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException("Outbox interrupted",e);}
            catch(Exception e){throw new IllegalStateException("Outbox delivery failed",e);}
            jdbc.update("UPDATE outbox_events SET status='SENT',sent_at=UTC_TIMESTAMP(6) WHERE event_id=?",row.get("event_id"));
        }
    }
}
