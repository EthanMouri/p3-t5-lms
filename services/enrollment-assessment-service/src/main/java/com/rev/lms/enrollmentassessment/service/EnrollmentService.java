package com.rev.lms.enrollmentassessment.service;

import com.rev.lms.enrollmentassessment.enums.Roles;
import java.security.Principal;
import java.time.Instant;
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
    public EnrollmentService(JdbcTemplate jdbc,CourseAccessService access,EnrollmentEvents events,ObjectMapper json,MeterRegistry metrics) {
        this.jdbc=jdbc;this.access=access;this.events=events;this.json=json;this.metrics=metrics;
    }
    private static String id(int course,int student){return course+"-"+student;}
    private static Map<String,Object> payload(int course,int student){return Map.of("courseId",course,"learnerId",student,"enrollmentId",id(course,student));}
    private int student(Principal p){var a=access.requireCurrent(p);if(a.getRoles()!=Roles.STUDENT)throw CourseAccessService.forbidden();return a.getUserId();}

    /** Serializes saga decisions against course archive, even when events arrive on different topics. */
    private boolean lockArchived(int course) {
        jdbc.update("INSERT IGNORE INTO enrollment_course_lifecycle(class_id) VALUES(?)",course);
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT archived FROM enrollment_course_lifecycle WHERE class_id=? FOR UPDATE",Boolean.class,course));
    }

    @Transactional
    public Map<String,Object> request(Principal p,int course){
        if(course<=0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid course.");
        int user=student(p);
        if(lockArchived(course))throw new ResponseStatusException(HttpStatus.CONFLICT,"Course is archived.");
        String saga=UUID.randomUUID().toString();
        try {jdbc.update("INSERT INTO student_classes(class_id,student_id,enrollment_status,requested_at) VALUES(?,?,'PENDING',UTC_TIMESTAMP(6))",course,user);}
        catch(DuplicateKeyException duplicate){
            if(jdbc.update("UPDATE student_classes SET enrollment_status='PENDING',requested_at=UTC_TIMESTAMP(6),decided_at=NULL,rejection_reason=NULL,completed_at=NULL WHERE class_id=? AND student_id=? AND enrollment_status='REJECTED'",course,user)!=1)
                throw new ResponseStatusException(HttpStatus.CONFLICT,"An enrollment already exists.");
        }
        jdbc.update("""
            INSERT INTO enrollment_saga_state(saga_id,class_id,student_id,current_step) VALUES(?,?,?,'VALIDATE_COURSE')
            ON DUPLICATE KEY UPDATE saga_id=VALUES(saga_id),current_step='VALIDATE_COURSE',saga_status='STARTED',failure_reason=NULL,created_at=UTC_TIMESTAMP(6)
            """,saga,course,user);
        events.emit("EnrollmentRequested",Integer.toString(user),payload(course,user));
        Map<String,Object> command=new HashMap<>(payload(course,user));command.put("sagaId",saga);
        events.emit("ValidateCourse",id(course,user),command);
        return status(course,user);
    }
    public Map<String,Object> mine(Principal p,int course){return status(course,student(p));}
    public Map<String,Object> byId(Principal p,String id){
        String[] split=id.split("-");
        if(split.length!=2)throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        try {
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
        if(ids.isEmpty()) return List.of();
        var catalog=access.courses.getTyped("/api/v1/courses/history-catalog",access.requireCurrent(p).token(),new org.springframework.core.ParameterizedTypeReference<List<Map<String,Object>>>(){});
        return catalog.stream().filter(row->ids.contains(access.courses.positiveInteger(row,"id"))).toList();
    }
    public List<Integer> rosterIds(Principal p,int course) {
        access.requireManager(p,course);
        return jdbc.queryForList("SELECT student_id FROM student_classes WHERE class_id=? AND enrollment_status IN ('CONFIRMED','COMPLETED') ORDER BY student_id",Integer.class,course);
    }

    private String validate(JsonNode envelope) {
        if(envelope.path("schemaVersion").asInt()!=1 || !envelope.path("payload").isObject())
            throw new IllegalArgumentException("Invalid event schema.");
        String eventId=UUID.fromString(envelope.path("eventId").asString("")).toString();
        Instant.parse(envelope.path("occurredAt").asString(""));
        return eventId;
    }
    private boolean first(String eventId,String consumer) {
        return jdbc.update("INSERT IGNORE INTO processed_events(event_id,consumer_name) VALUES(?,?)",eventId,consumer)==1;
    }

    @KafkaListener(topics="lms.saga.enrollment.replies")
    @Transactional
    public void reply(@Header(KafkaHeaders.RECEIVED_KEY) String key,String message){
        JsonNode envelope=json.readTree(message), payload=envelope.path("payload");
        String type=envelope.path("eventType").asString("");
        if(!Set.of("CourseValidated","CourseRejected").contains(type))throw new IllegalArgumentException("Invalid saga reply.");
        String eventId=validate(envelope);
        String saga=UUID.fromString(payload.path("sagaId").asString("")).toString();
        int course=payload.path("courseId").asInt(),user=Integer.parseInt(payload.path("learnerId").asString(""));
        if(course<=0||user<=0||!id(course,user).equals(key)||!key.equals(payload.path("enrollmentId").asString("")))
            throw new IllegalArgumentException("Saga key mismatch.");
        boolean archived=lockArchived(course);
        var rows=jdbc.queryForList("SELECT saga_id FROM enrollment_saga_state WHERE saga_id=? AND class_id=? AND student_id=? AND saga_status='STARTED' FOR UPDATE",saga,course,user);
        // Delayed reply to an expired/replaced saga is harmless.
        if(rows.isEmpty()||!first(eventId,"enrollment-reply"))return;
        decide(course,user,!archived&&type.equals("CourseValidated"),archived?"COURSE_ARCHIVED":payload.path("reason").asString("COURSE_REJECTED"));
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
        // Lock course first, same order as request/reply/archive. Recheck timeout after acquiring lock.
        for(var row:jdbc.queryForList("SELECT class_id,student_id FROM enrollment_saga_state WHERE saga_status='STARTED' AND created_at<UTC_TIMESTAMP(6)-INTERVAL 60 SECOND ORDER BY class_id,student_id LIMIT 100")){
            int course=((Number)row.get("class_id")).intValue(),user=((Number)row.get("student_id")).intValue();
            lockArchived(course);
            if(!jdbc.queryForList("SELECT saga_id FROM enrollment_saga_state WHERE class_id=? AND student_id=? AND saga_status='STARTED' AND created_at<UTC_TIMESTAMP(6)-INTERVAL 60 SECOND FOR UPDATE",course,user).isEmpty())
                decide(course,user,false,"VALIDATION_TIMEOUT");
        }
    }
    @KafkaListener(topics="lms.course.events")
    @Transactional
    public void archive(@Header(KafkaHeaders.RECEIVED_KEY) String key,String message){
        var envelope=json.readTree(message);
        if(!"CourseArchived".equals(envelope.path("eventType").asString("")))return;
        String eventId=validate(envelope);
        int course=envelope.path("payload").path("courseId").asInt();
        if(course<=0||!Integer.toString(course).equals(key))throw new IllegalArgumentException("Invalid archive event.");
        lockArchived(course);
        if(!first(eventId,"enrollment-archive"))return;
        jdbc.update("UPDATE enrollment_course_lifecycle SET archived=TRUE WHERE class_id=?",course);
        // Preserve confirmed enrollment and attempt history; reject requests still in validation.
        for(var student:jdbc.queryForList("SELECT student_id FROM student_classes WHERE class_id=? AND enrollment_status='PENDING'",Integer.class,course))
            decide(course,student,false,"COURSE_ARCHIVED");
    }
    @KafkaListener(topics="lms.content.events")
    @Transactional
    public void completion(@Header(KafkaHeaders.RECEIVED_KEY) String key,String message){
        var envelope=json.readTree(message);
        String type=envelope.path("eventType").asString("");
        if(!Set.of("CourseCompleted","CourseCompletionRevoked","CourseRequirementsChanged","LessonCompleted","LessonCompletionRevoked").contains(type))return;
        String eventId=validate(envelope);
        var p=envelope.path("payload");int course=p.path("courseId").asInt();
        if(course<=0)throw new IllegalArgumentException("Invalid completion course.");
        long revision=p.path("progressRevision").asLong(-1);
        if("CourseRequirementsChanged".equals(type)) {
            if(!Integer.toString(course).equals(key)||!p.path("completedLearnerIds").isArray()||revision<0)
                throw new IllegalArgumentException("Invalid requirements event.");
            Set<Integer> complete=new HashSet<>();
            for(var value:p.path("completedLearnerIds")) {
                int learner=value.asInt();if(learner<=0)throw new IllegalArgumentException("Invalid learner.");
                complete.add(learner);
            }
            if(!first(eventId,"enrollment-progress"))return;
            for(int learner:jdbc.queryForList("SELECT student_id FROM student_classes WHERE class_id=? AND enrollment_status IN ('CONFIRMED','COMPLETED') ORDER BY student_id FOR UPDATE",Integer.class,course))
                applyCompletion(course,learner,complete.contains(learner),revision);
        } else {
            int user=p.path("learnerId").asInt();
            if(user<=0||!Integer.toString(user).equals(key))throw new IllegalArgumentException("Invalid completion learner.");
            if(!first(eventId,"enrollment-progress"))return;
            // Older lesson events did not include revision; keep legacy course-level event compatibility.
            if(type.startsWith("Lesson") && revision<0)return;
            boolean complete=type.startsWith("Lesson")
                    ? p.path("totalLessons").asInt()>0 && p.path("completedLessons").asInt()==p.path("totalLessons").asInt()
                    : "CourseCompleted".equals(type);
            applyCompletion(course,user,complete,revision);
        }
    }
    private void applyCompletion(int course,int user,boolean complete,long revision) {
        var rows=jdbc.queryForList("SELECT enrollment_status,progress_revision FROM student_classes WHERE class_id=? AND student_id=? FOR UPDATE",course,user);
        if(rows.isEmpty())return;
        var row=rows.getFirst();
        String old=(String)row.get("enrollment_status");
        if(!Set.of("CONFIRMED","COMPLETED").contains(old))return;
        Number previous=(Number)row.get("progress_revision");
        if(previous!=null && revision<=previous.longValue())return;
        String next=complete?"COMPLETED":"CONFIRMED";
        jdbc.update("UPDATE student_classes SET enrollment_status=?,completed_at=CASE WHEN ?='CONFIRMED' THEN NULL ELSE COALESCE(completed_at,UTC_TIMESTAMP(6)) END,progress_revision=? WHERE class_id=? AND student_id=?",next,next,revision<0?null:revision,course,user);
        if(!next.equals(old)) events.emit(complete?"EnrollmentCompleted":"EnrollmentCompletionRevoked",Integer.toString(user),payload(course,user));
    }
}
