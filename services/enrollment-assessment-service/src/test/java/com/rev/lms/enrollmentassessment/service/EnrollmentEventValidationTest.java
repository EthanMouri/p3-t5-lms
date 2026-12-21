package com.rev.lms.enrollmentassessment.service;
import com.rev.lms.enrollmentassessment.enums.Roles;
import java.util.*;
import java.security.Principal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

class EnrollmentEventValidationTest {
    final JdbcTemplate jdbc=mock(JdbcTemplate.class);
    final EnrollmentEvents events=mock(EnrollmentEvents.class);
    final CourseAccessService access=mock(CourseAccessService.class);
    final Principal principal=mock(Principal.class);
    final ObjectMapper json=new ObjectMapper();
    final EnrollmentService service=new EnrollmentService(jdbc,access,events,json,new SimpleMeterRegistry());
    String envelope(String type,Object payload,int version){
        return json.writeValueAsString(Map.of("eventType",type,"eventId",UUID.randomUUID().toString(),"occurredAt",Instant.now().toString(),"schemaVersion",version,"payload",payload));
    }
    String event(String type,Map<String,Object> data){return envelope(type,data,1);}
    @Test void malformedAndUnrelatedEventsDoNotChangeEnrollment(){
        var payload=new HashMap<String,Object>(Map.of("courseId",2,"learnerId",31,"enrollmentId","2-31","sagaId",UUID.randomUUID().toString()));
        assertThrows(IllegalArgumentException.class,()->service.reply("2-31",event("Other",payload)));
        assertThrows(IllegalArgumentException.class,()->service.reply("2-31",envelope("CourseValidated",payload,2)));
        assertThrows(IllegalArgumentException.class,()->service.reply("2-31",envelope("CourseValidated",List.of(),1)));
        assertThrows(IllegalArgumentException.class,()->service.reply("wrong",event("CourseValidated",payload)));
        payload.put("enrollmentId","2-32");
        assertThrows(IllegalArgumentException.class,()->service.reply("2-31",event("CourseValidated",payload)));
        payload.put("learnerId",0);
        assertThrows(IllegalArgumentException.class,()->service.reply("2-0",event("CourseValidated",payload)));
        payload.put("courseId",0);
        assertThrows(IllegalArgumentException.class,()->service.reply("0-0",event("CourseValidated",payload)));
        service.archive("2",event("CoursePublished",Map.of("courseId",2)));
        assertThrows(IllegalArgumentException.class,()->service.archive("0",event("CourseArchived",Map.of("courseId",0))));
        assertThrows(IllegalArgumentException.class,()->service.archive("1",event("CourseArchived",Map.of("courseId",2))));
        service.completion("31",event("Other",Map.of("courseId",2)));
        assertThrows(IllegalArgumentException.class,()->service.completion("31",event("CourseCompleted",Map.of("courseId",0,"learnerId",31))));
        assertThrows(IllegalArgumentException.class,()->service.completion("31",event("CourseCompleted",Map.of("courseId",2,"learnerId",0))));
        assertThrows(IllegalArgumentException.class,()->service.completion("wrong",event("CourseCompleted",Map.of("courseId",2,"learnerId",31))));
        assertThrows(IllegalArgumentException.class,()->service.completion("wrong",event("CourseRequirementsChanged",Map.of("courseId",2,"progressRevision",1,"completedLearnerIds",List.of()))));
        assertThrows(IllegalArgumentException.class,()->service.completion("2",event("CourseRequirementsChanged",Map.of("courseId",2,"progressRevision",1,"completedLearnerIds","invalid"))));
        assertThrows(IllegalArgumentException.class,()->service.completion("2",event("CourseRequirementsChanged",Map.of("courseId",2,"completedLearnerIds",List.of()))));
        assertThrows(IllegalArgumentException.class,()->service.completion("2",event("CourseRequirementsChanged",Map.of("courseId",2,"progressRevision",1,"completedLearnerIds",List.of(0)))));
        verifyNoInteractions(jdbc,events);
    }
    @Test void duplicateFailedAndArchivedDecisionsAreIdempotent(){
        var data=Map.<String,Object>of("courseId",2,"learnerId",31,"enrollmentId","2-31","sagaId",UUID.randomUUID().toString());
        when(jdbc.queryForList(startsWith("SELECT saga_id"),eq(data.get("sagaId")),eq(2),eq(31))).thenReturn(List.of(Map.of("saga_id",data.get("sagaId"))));
        when(jdbc.queryForObject(startsWith("SELECT archived"),eq(Boolean.class),eq(2))).thenReturn(true);
        when(jdbc.update(startsWith("INSERT IGNORE INTO processed_events"),anyString(),eq("enrollment-reply"))).thenReturn(0,1,1);
        service.reply("2-31",event("CourseValidated",data));
        verifyNoInteractions(events);
        // Processing is first seen but the pending row was already decided.
        service.reply("2-31",event("CourseValidated",data));
        verifyNoInteractions(events);
        when(jdbc.update(startsWith("UPDATE student_classes SET enrollment_status="),eq("REJECTED"),eq("COURSE_ARCHIVED"),eq(2),eq(31))).thenReturn(1);
        service.reply("2-31",event("CourseValidated",data));
        verify(events).emit(eq("EnrollmentRejected"),eq("31"),argThat(p->"COURSE_ARCHIVED".equals(p.get("reason"))));
    }
    @Test void progressMissingPendingAndLegacyRevisionsAreHandled(){
        when(jdbc.update(startsWith("INSERT IGNORE INTO processed_events"),anyString(),eq("enrollment-progress"))).thenReturn(1);
        var data=new HashMap<String,Object>(Map.of("courseId",2,"learnerId",31,"progressRevision",1));
        service.completion("31",event("CourseCompleted",data));
        when(jdbc.queryForList(startsWith("SELECT enrollment_status,progress_revision"),eq(2),eq(31))).thenReturn(List.of(Map.of("enrollment_status","PENDING")));
        service.completion("31",event("CourseCompleted",data));
        verifyNoInteractions(events);
        when(jdbc.queryForList(startsWith("SELECT enrollment_status,progress_revision"),eq(2),eq(31))).thenReturn(List.of(Map.of("enrollment_status","CONFIRMED")));
        data.put("totalLessons",0);data.put("completedLessons",0);
        service.completion("31",event("LessonCompleted",data));
        verify(events,never()).emit(anyString(),anyString(),anyMap());
        data.remove("progressRevision");
        service.completion("31",event("CourseCompleted",data));
        verify(events).emit(eq("EnrollmentCompleted"),eq("31"),anyMap());
        verify(jdbc).update(startsWith("UPDATE student_classes SET enrollment_status="),eq("COMPLETED"),eq("COMPLETED"),isNull(),eq(2),eq(31));
    }
    @Test void malformedAndMissingEnrollmentIdsReturnNotFound(){
        when(access.requireCurrent(principal)).thenReturn(new CourseAccessService.Actor(31,Roles.STUDENT,"token"));
        for(String id:List.of("bad","a-31","2-no")){
            assertEquals(404,assertThrows(ResponseStatusException.class,()->service.byId(principal,id)).getStatusCode().value());
        }
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.mine(principal,2)).getStatusCode().value());
        when(access.requireCurrent(principal)).thenReturn(new CourseAccessService.Actor(11,Roles.ADMIN,"token"));
        when(jdbc.queryForList(startsWith("SELECT enrollment_status,rejection_reason"),eq(2),eq(31))).thenReturn(List.of(Map.of("enrollment_status","CONFIRMED")));
        assertEquals("CONFIRMED",service.byId(principal,"2-31").get("status"));
    }
    @Test void catalogJoinsOnlyOwnedEnrollmentIds() throws Exception {
        try(var f=new LocalServiceHttpFixture()){
            var actualAccess=new CourseAccessService(jdbc,f.url());
            var learner=new JwtAuthenticationToken(Jwt.withTokenValue("test").header("alg","RS256").subject("31").build(),List.of(new SimpleGrantedAuthority("ROLE_STUDENT")));
            var actual=new EnrollmentService(jdbc,actualAccess,events,json,new SimpleMeterRegistry());
            assertTrue(actual.enrolled(learner).isEmpty());assertEquals(0,f.calls.get());
            when(jdbc.queryForList(startsWith("SELECT class_id"),eq(Integer.class),eq(31))).thenReturn(List.of(2,4));
            f.body.set("[{\"id\":2,\"title\":\"Mine\"},{\"id\":3,\"title\":\"Not mine\"},{\"id\":4,\"title\":\"Archived\"}]");
            assertEquals(List.of(2,4),actual.enrolled(learner).stream().map(row->row.get("id")).toList());
            assertEquals("/api/v1/courses/history-catalog",f.path.get());
        }
    }
}
