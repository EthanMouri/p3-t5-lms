package com.rev.lms.enrollmentassessment.service;

import com.rev.lms.enrollmentassessment.enums.Roles;
import java.security.Principal;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import io.micrometer.core.instrument.MeterRegistry;

@Service
public class EnrollmentService {
    private final JdbcTemplate jdbc;
    private final CourseAccessService access;
    private final EnrollmentEvents events;
    private final ObjectMapper json;
    private final MeterRegistry metrics;
    public EnrollmentService(JdbcTemplate jdbc,CourseAccessService access,EnrollmentEvents events,ObjectMapper json,MeterRegistry metrics){this.jdbc=jdbc;this.access=access;this.events=events;this.json=json;this.metrics=metrics;}
    private static String id(int course,int student){return course+"-"+student;}
    private static Map<String,Object> payload(int course,int student){return Map.of("courseId",course,"learnerId",student,"enrollmentId",id(course,student),"enrolmentId",id(course,student));}
    private int student(Principal p){var a=access.requireCurrent(p);if(a.getRoles()!=Roles.STUDENT)throw CourseAccessService.forbidden();return a.getUserId();}
    @Transactional
    public Map<String,Object> request(Principal p,int course){
        if(course<=0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid course.");
        int user=student(p);String saga=UUID.randomUUID().toString();
        try {jdbc.update("INSERT INTO student_classes(class_id,student_id,enrollment_status,requested_at) VALUES(?,?,'PENDING',UTC_TIMESTAMP(6))",course,user);}
        catch(DuplicateKeyException duplicate){throw new ResponseStatusException(HttpStatus.CONFLICT,"An enrollment already exists.");}
        jdbc.update("INSERT INTO enrollment_saga_state(saga_id,class_id,student_id,current_step) VALUES(?,?,?,'VALIDATE_COURSE')",saga,course,user);
        events.emit("EnrollmentRequested",Integer.toString(user),payload(course,user));
        Map<String,Object> command=new HashMap<>(payload(course,user));command.put("sagaId",saga);
        events.emit("ValidateCourse",id(course,user),command);
        return status(course,user);
    }
    public Map<String,Object> mine(Principal p,int course){return status(course,student(p));}
    public Map<String,Object> byId(Principal p,String id){
        String[] split=id.split("-");
        if(split.length!=2)throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        try{
            int course=Integer.parseInt(split[0]),user=Integer.parseInt(split[1]);
            var a=access.requireCurrent(p);
            if(a.getRoles()!=Roles.ADMIN && (a.getRoles()!=Roles.STUDENT||a.getUserId()!=user))throw CourseAccessService.forbidden();
            return status(course,user);
        }catch(NumberFormatException e){throw new ResponseStatusException(HttpStatus.NOT_FOUND);}
    }
    private Map<String,Object> status(int course,int student){
        var rows=jdbc.queryForList("SELECT enrollment_status,rejection_reason FROM student_classes WHERE class_id=? AND student_id=?",course,student);
        if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Enrollment not found.");
        Map<String,Object> result=new LinkedHashMap<>();
        result.putAll(payload(course,student));result.put("classId",course);result.put("studentId",student);
        result.put("enrollmentStatus",rows.getFirst().get("enrollment_status"));result.put("status",rows.getFirst().get("enrollment_status"));result.put("rejectionReason",rows.getFirst().get("rejection_reason"));return result;
    }
    public List<Map<String,Object>> enrolled(Principal p){
        int user=student(p);
        Set<Integer> ids=new HashSet<>(jdbc.queryForList("SELECT class_id FROM student_classes WHERE student_id=? AND enrollment_status IN ('CONFIRMED','COMPLETED')",Integer.class,user));
        var catalog=access.courses.getTyped("/api/courses",access.requireCurrent(p).token(),new org.springframework.core.ParameterizedTypeReference<List<Map<String,Object>>>(){});
        return catalog.stream().filter(row->ids.contains(access.courses.positiveInteger(row,"id"))).toList();
    }
    @KafkaListener(topics="lms.saga.enrollment.replies")
    @Transactional
    public void reply(@Header(KafkaHeaders.RECEIVED_KEY) String key,String message){
        JsonNode envelope=json.readTree(message), payload=envelope.path("payload");
        String type=envelope.path("eventType").asString("");
        if(!Set.of("CourseValidated","CourseRejected").contains(type)||envelope.path("schemaVersion").asInt()!=1)throw new IllegalArgumentException("Invalid saga reply.");
        String saga=payload.path("sagaId").asString("");
        int course=payload.path("courseId").asInt(),user=Integer.parseInt(payload.path("learnerId").asString(""));
        String replyEnrollmentId = payload.path("enrollmentId").asString("");

if (replyEnrollmentId.isBlank()) {
    replyEnrollmentId = payload.path("enrolmentId").asString("");
}

if (!key.equals(id(course, user)) || !key.equals(replyEnrollmentId)) {
    throw new IllegalArgumentException("Saga key mismatch.");
}
        var rows=jdbc.queryForList("SELECT saga_id FROM enrollment_saga_state WHERE saga_id=? AND class_id=? AND student_id=? FOR UPDATE",saga,course,user);
        if(rows.isEmpty())throw new IllegalArgumentException("Unknown saga.");
        UUID.fromString(envelope.path("eventId").asString(""));
        if(jdbc.update("INSERT IGNORE INTO processed_events(event_id,consumer_name) VALUES(?,'enrollment-reply')",envelope.path("eventId").asString(""))==0)return;
        decide(course,user,type.equals("CourseValidated"),payload.path("reason").asString("COURSE_REJECTED"));
    }
    private void decide(int course,int user,boolean confirmed,String reason){
        if(jdbc.update("UPDATE student_classes SET enrollment_status=?,decided_at=UTC_TIMESTAMP(6),rejection_reason=? WHERE class_id=? AND student_id=? AND enrollment_status='PENDING'",confirmed?"CONFIRMED":"REJECTED",confirmed?null:reason,course,user)==0)return;
        jdbc.update("UPDATE enrollment_saga_state SET current_step='DONE',saga_status=?,failure_reason=? WHERE class_id=? AND student_id=?",confirmed?"COMPLETED":"FAILED",confirmed?null:reason,course,user);
        Map<String,Object> event=new HashMap<>(payload(course,user));if(!confirmed)event.put("reason",reason);
        events.emit(confirmed?"EnrollmentConfirmed":"EnrollmentRejected",Integer.toString(user),event);
        metrics.counter("lms.enrollment.saga.outcome","outcome",confirmed?"confirmed":"rejected").increment();
    }
    @Scheduled(fixedDelay=5000)
    @Transactional
    public void timeouts(){
        for(var row:jdbc.queryForList("SELECT class_id,student_id FROM enrollment_saga_state WHERE saga_status='STARTED' AND created_at<UTC_TIMESTAMP(6)-INTERVAL 60 SECOND LIMIT 100 FOR UPDATE SKIP LOCKED"))
            decide(((Number)row.get("class_id")).intValue(),((Number)row.get("student_id")).intValue(),false,"VALIDATION_TIMEOUT");
    }
    @KafkaListener(topics="lms.course.events")
    @Transactional
    public void archive(@Header(KafkaHeaders.RECEIVED_KEY) String key,String message){
        var envelope=json.readTree(message);
        if(!"CourseArchived".equals(envelope.path("eventType").asString("")))return;
        int course=envelope.path("payload").path("courseId").asInt();
        if(course<=0||!key.equals(Integer.toString(course)))throw new IllegalArgumentException("Invalid archive event.");
        // Preserve confirmed enrollment and attempt history; reject requests still in validation.
        for(var student:jdbc.queryForList("SELECT student_id FROM student_classes WHERE class_id=? AND enrollment_status='PENDING'",Integer.class,course))
            decide(course,student,false,"COURSE_ARCHIVED");
    }
    @KafkaListener(topics="lms.content.events")
    @Transactional
    public void completion(@Header(KafkaHeaders.RECEIVED_KEY) String key,String message){
        var envelope=json.readTree(message);
        if(!"CourseCompleted".equals(envelope.path("eventType").asString("")))return;
        var p=envelope.path("payload");int course=p.path("courseId").asInt(),user=p.path("learnerId").asInt();
        if(!key.equals(Integer.toString(user))||course<=0||user<=0)throw new IllegalArgumentException("Invalid completion.");
        if(jdbc.update("UPDATE student_classes SET enrollment_status='COMPLETED',completed_at=UTC_TIMESTAMP(6) WHERE class_id=? AND student_id=? AND enrollment_status='CONFIRMED'",course,user)==1)
            events.emit("EnrollmentCompleted",key,payload(course,user));
    }
}
