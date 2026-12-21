package com.rev.lms.enrollmentassessment.service;

import com.rev.lms.enrollmentassessment.controller.EnrollmentReportingController;
import com.rev.lms.enrollmentassessment.dto.request.*;
import com.rev.lms.enrollmentassessment.dto.response.*;
import com.rev.lms.enrollmentassessment.enums.Roles;
import com.rev.lms.enrollmentassessment.repository.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.bson.Document;
import java.security.Principal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Runs against a separately provisioned, disposable schema. Never uses localhost:3307 defaults. */
@EnabledIfEnvironmentVariable(named="RUN_ENROLLMENT_DATABASE_TESTS",matches="true")
class EnrollmentDatabaseWorkflowTest {
    static JdbcTemplate jdbc;
    static DataSourceTransactionManager tx;
    static final Clock clock=Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"),ZoneOffset.UTC);
    static final int COURSE=970021, STUDENT=970031, TEACHER=970011;
    final Principal student=mock(Principal.class), teacher=mock(Principal.class);
    final CourseAccessService access=mock(CourseAccessService.class);
    final EnrollmentEvents events=mock(EnrollmentEvents.class);
    final ModuleSqlRepository modules=mock(ModuleSqlRepository.class);
    final String module=UUID.randomUUID().toString(), destination=UUID.randomUUID().toString();
    AssessmentSqlRepository sql;
    AssessmentAttemptRepository attempts;
    AssessmentContentRepository content;
    AssessmentAuthoringService author;
    AssessmentAttemptService service;
    AssessmentReaderService reader;
    AssessmentGradeSyncService sync;
    AssessmentModuleGuard guard;
    @BeforeAll static void connect() {
        String url=System.getenv("ENROLLMENT_TEST_DATABASE_URL");
        assertNotNull(url,"Use the disposable DB verification script.");
        assertFalse(url.contains(":3307/"),"Never run write tests against the development database.");
        var ds=new DriverManagerDataSource(url,"enrollment_assessment_service",Objects.requireNonNull(System.getenv("ENROLLMENT_TEST_DATABASE_PASSWORD")));
        Flyway.configure().dataSource(ds).baselineOnMigrate(true).baselineVersion("0").load().migrate();
        jdbc=new JdbcTemplate(ds);tx=new DataSourceTransactionManager(ds);
    }
    @BeforeEach void setup() {
        jdbc.update("INSERT INTO student_classes(class_id,student_id,enrollment_status) VALUES(?,?,'CONFIRMED')",COURSE,STUDENT);
        sql=new AssessmentSqlRepository(jdbc); attempts=new AssessmentAttemptRepository(jdbc); content=new AssessmentContentRepository(jdbc);
        guard=new AssessmentModuleGuard(jdbc,access);
        var editor=new CourseAccessService.Actor(TEACHER,Roles.TEACHER,"teacher-token");
        var learner=new CourseAccessService.Actor(STUDENT,Roles.STUDENT,"student-token");
        when(access.requireCurrent(teacher)).thenReturn(editor);when(access.requireManager(teacher,COURSE)).thenReturn(editor);
        when(access.requireEditor(teacher,COURSE)).thenReturn(editor);when(access.requireReader(teacher,COURSE)).thenReturn(editor);
        when(access.requireCurrent(student)).thenReturn(learner);when(access.requireReader(student,COURSE)).thenReturn(learner);
        when(access.requireEnrollment(student,COURSE)).thenReturn(learner);
        when(modules.findModule(teacher,COURSE,module)).thenReturn(Optional.of(new ModuleSummary(module,"Module",0,List.of())));
        when(modules.findModule(teacher,COURSE,destination)).thenReturn(Optional.of(new ModuleSummary(destination,"Destination",1,List.of())));
        var publication=new AssessmentPublicationService(clock);
        author=new AssessmentAuthoringService(access,modules,sql,content,attempts,tx,clock,publication,events,guard);
        sync=new AssessmentGradeSyncService(sql,attempts,events,tx,clock);
        service=new AssessmentAttemptService(access,author,attempts,sql,modules,sync,tx,clock);
        reader=new AssessmentReaderService(access,content,attempts,service,author,clock,publication);
    }
    @AfterEach void cleanup() {
        if(jdbc==null)return;
        for(String table:List.of("assessment_grade_events","grades","assessment_attempts","assessment_content"))
            jdbc.update("DELETE FROM "+table+" WHERE assessment_id IN (SELECT assessment_id FROM assessments WHERE class_id=?)",COURSE);
        jdbc.update("DELETE FROM assessments WHERE class_id=?",COURSE);
        for(String table:List.of("enrollment_saga_state","student_classes","assessment_module_guard","enrollment_course_lifecycle"))
            jdbc.update("DELETE FROM "+table+" WHERE class_id=?",COURSE);
    }
    private AssessmentSaveRequest input(String name,long version,boolean publish) {
        return new AssessmentSaveRequest(name,"description",clock.instant().minusSeconds(60),clock.instant().plusSeconds(3600),
                5,3,List.of(new AssessmentQuestionInput("q","Choose",List.of(new AssessmentOptionInput("a","Correct"),new AssessmentOptionInput("b","Wrong")),"a")),
                false,0,List.of(),publish,version);
    }
    @Test void authorPublishMoveAttemptGradeAndArchive() {
        assertEquals("Draft",author.newEditor(teacher,COURSE,module).publicationStatus());
        var draft=author.create(teacher,COURSE,module,input("Draft",0,false));
        int id=draft.id();
        assertEquals("Draft",author.editor(teacher,id).publicationStatus());
        assertThrows(ResponseStatusException.class,()->author.published(id));
        assertTrue(reader.forCourse(student,COURSE).isEmpty());
        var published=author.update(teacher,id,input("Quiz",draft.version(),true));
        assertEquals("Published",author.editor(teacher,id).publicationStatus());
        assertEquals("Quiz",reader.forCourse(student,COURSE).get(id).title());
        assertThrows(ResponseStatusException.class,()->author.update(teacher,id,input("Stale",draft.version(),true)));
        author.move(teacher,id,new AssessmentMoveRequest(module,destination,0));
        assertEquals(destination,author.reference(id).moduleId());
        assertEquals(0,sql.referenceState(id).position());
        author.retryReference(teacher,id);
        assertThrows(ResponseStatusException.class,()->author.move(teacher,id,new AssessmentMoveRequest(module,destination,0)));
        var request=UUID.randomUUID().toString();
        var started=service.start(student,id,request);
        assertEquals(started.attemptId(),service.start(student,id,request).attemptId());
        assertEquals(started.attemptId(),service.start(student,id,UUID.randomUUID().toString()).attemptId());
        assertThrows(ResponseStatusException.class,()->author.delete(teacher,id));
        assertThrows(ResponseStatusException.class,()->service.load(student,id,UUID.randomUUID().toString()));
        assertThrows(ResponseStatusException.class,()->service.start(student,id,"bad-id"));
        assertThrows(ResponseStatusException.class,()->service.start(teacher,id,UUID.randomUUID().toString()));
        var question=started.questions().getFirst();
        var answer=Map.of(question.id(),question.options().getFirst().id());
        assertThrows(ResponseStatusException.class,()->service.save(student,id,started.attemptId(),new AssessmentAnswersRequest(Map.of("forged","a"),started.revision())));
        var saved=service.save(student,id,started.attemptId(),new AssessmentAnswersRequest(answer,started.revision()));
        assertEquals(answer,saved.answers());
        assertThrows(ResponseStatusException.class,()->service.save(student,id,started.attemptId(),new AssessmentAnswersRequest(answer,started.revision())));
        var result=service.submit(student,id,started.attemptId(),new AssessmentAnswersRequest(answer,saved.revision()));
        assertEquals("SUBMITTED",result.status());assertEquals(1,result.earnedPoints());assertEquals(1,result.totalPoints());
        assertEquals(result.attemptId(),service.submit(student,id,started.attemptId(),new AssessmentAnswersRequest(answer,saved.revision())).attemptId());
        verify(events,times(1)).emit(eq("AssessmentGraded"),eq(Integer.toString(STUDENT)),anyMap());
        assertTrue(reader.forCourse(student,COURSE).get(id).completed());
        assertFalse(reader.preview(teacher,id).isEmpty());
        assertEquals(1,reader.detail(student,id).attempts().size());
        var attempt=attempts.find(result.attemptId());assertEquals(Boolean.TRUE,attempt.getBoolean("grade_synced"));
        assertTrue(attempts.feedback(result.attemptId(),id,STUDENT,"Good work",TEACHER,clock.instant().plusSeconds(1)));
        sync.sync(attempts.find(result.attemptId()));
        assertEquals("Good work",attempts.owned(result.attemptId(),id,STUDENT).getString("feedback"));
        author.delete(teacher,id);
        assertTrue(author.reference(id).archived());
        author.delete(teacher,id);
        assertEquals("SUBMITTED",service.load(student,id,result.attemptId()).status());
        assertTrue(reader.forCourse(student,COURSE).isEmpty());
    }
    @Test void deletionGuardPreventsNewReferenceAndKeepsExistingAssessment() {
        new org.springframework.transaction.support.TransactionTemplate(tx).executeWithoutResult(s->guard.reserve(teacher,COURSE,module));
        assertThrows(ResponseStatusException.class,()->author.create(teacher,COURSE,module,input("Blocked",0,true)));
        guard.release(teacher,COURSE,module);
        var created=author.create(teacher,COURSE,module,input("Allowed",0,true));
        assertThrows(ResponseStatusException.class,()->guard.reserve(teacher,COURSE,module));
        assertFalse(author.reference(created.id()).archived());
        author.delete(teacher,created.id());
        guard.reserve(teacher,COURSE,module);
        assertThrows(ResponseStatusException.class,()->guard.requireAvailable(COURSE,module));
        assertThrows(ResponseStatusException.class,()->guard.requireAvailable(COURSE,"invalid"));
    }
    @Test void rejectedEnrollmentCanRetryAndOldRepliesCannotWin() {
        int fresh=STUDENT+1;
        when(access.requireCurrent(student)).thenReturn(new CourseAccessService.Actor(fresh,Roles.STUDENT,"token"));
        var enrollment=new EnrollmentService(jdbc,access,events,new ObjectMapper(),new SimpleMeterRegistry());
        var transaction=new org.springframework.transaction.support.TransactionTemplate(tx);
        String key=COURSE+"-"+fresh;
        var base=Map.<String,Object>of("courseId",COURSE,"learnerId",fresh,"enrollmentId",key);
        assertEquals("PENDING",transaction.execute(s->enrollment.request(student,COURSE)).get("status"));
        String first=jdbc.queryForObject("SELECT saga_id FROM enrollment_saga_state WHERE class_id=? AND student_id=?",String.class,COURSE,fresh);
        Map<String,Object> data=new HashMap<>(base);data.put("sagaId",first);data.put("reason","COURSE_REJECTED");
        transaction.executeWithoutResult(s->enrollment.reply(key,event("CourseRejected",data)));
        assertEquals("REJECTED",enrollment.mine(student,COURSE).get("status"));
        transaction.executeWithoutResult(s->enrollment.request(student,COURSE));
        transaction.executeWithoutResult(s->enrollment.reply(key,event("CourseValidated",data)));
        assertEquals("PENDING",enrollment.mine(student,COURSE).get("status"));
        data.put("sagaId",jdbc.queryForObject("SELECT saga_id FROM enrollment_saga_state WHERE class_id=? AND student_id=?",String.class,COURSE,fresh));
        transaction.executeWithoutResult(s->enrollment.reply(key,event("CourseValidated",data)));
        assertEquals("CONFIRMED",enrollment.byId(student,key).get("status"));
        assertTrue(enrollment.rosterIds(teacher,COURSE).contains(fresh));
        Map<String,Object> payload=new HashMap<>(base);payload.put("progressRevision",2);
        transaction.executeWithoutResult(s->enrollment.completion(Integer.toString(fresh),event("CourseCompleted",payload)));
        assertEquals("COMPLETED",enrollment.mine(student,COURSE).get("status"));
        payload.put("progressRevision",3);
        transaction.executeWithoutResult(s->enrollment.completion(Integer.toString(fresh),event("CourseCompletionRevoked",payload)));
        payload.put("progressRevision",2);
        transaction.executeWithoutResult(s->enrollment.completion(Integer.toString(fresh),event("CourseCompleted",payload)));
        assertEquals("CONFIRMED",enrollment.mine(student,COURSE).get("status"));
        transaction.executeWithoutResult(s->enrollment.archive(Integer.toString(COURSE),event("CourseArchived",base)));
        assertThrows(ResponseStatusException.class,()->enrollment.request(student,COURSE));
        assertEquals("CONFIRMED",enrollment.mine(student,COURSE).get("status"));
        var report=new EnrollmentReportingController(jdbc);
        assertTrue(report.enrollmentCount()>=2);assertTrue(report.assessmentCount()>=0);
    }
    private String event(String type,Map<String,Object> data){
        return new ObjectMapper().writeValueAsString(Map.of("eventId",UUID.randomUUID().toString(),"eventType",type,"schemaVersion",1,"occurredAt",clock.instant().toString(),"payload",data));
    }

    private void status(int code,Runnable action){assertEquals(code,assertThrows(ResponseStatusException.class,action::run).getStatusCode().value());}
    private AssessmentSaveRequest settings(String title,long version,boolean publish,Instant start,Instant end,Integer limit,int allowed){
        var base=input(title,version,publish);
        return new AssessmentSaveRequest(title,base.description(),start,end,limit,allowed,base.fixedQuestions(),false,0,List.of(),publish,version);
    }
    @Test void historicalDetailIsAllowedOnlyForSubmittedAttemptsAndManagersSeeDrafts(){
        var draft=author.create(teacher,COURSE,module,input("Draft",0,false));
        int id=draft.id();
        when(access.requireEnrollment(teacher,COURSE)).thenReturn(new CourseAccessService.Actor(TEACHER,Roles.TEACHER,"token"));
        assertEquals("Draft",reader.detail(teacher,id).assessment().title());
        assertEquals("Draft",reader.forCourse(teacher,COURSE,true).get(id).title());
        var published=author.update(teacher,id,input("Published",draft.version(),true));
        assertEquals("Published",reader.detail(teacher,id).assessment().title());
        int another=author.create(teacher,COURSE,module,input("Separate quiz",0,true)).id();
        var started=service.start(student,id,UUID.randomUUID().toString());
        sync.sync(attempts.find(started.attemptId())); // An in-progress attempt must not produce a grade event.
        verify(events,never()).emit(eq("AssessmentGraded"),anyString(),anyMap());
        assertNull(reader.forCourse(student,COURSE).get(another).activeAttemptId());
        assertEquals("IN_PROGRESS",service.load(student,id,started.attemptId()).status());
        assertEquals(started.attemptId(),reader.forCourse(student,COURSE).get(id).activeAttemptId());
        doThrow(CourseAccessService.forbidden()).when(access).requireReader(student,COURSE);
        status(403,()->reader.detail(student,id));
        doReturn(new CourseAccessService.Actor(STUDENT,Roles.STUDENT,"token")).when(access).requireReader(student,COURSE);
        service.submit(student,id,started.attemptId(),new AssessmentAnswersRequest(null,started.revision()));
        service.start(student,id,UUID.randomUUID().toString()); // Historical reads must omit the active attempt.
        doThrow(CourseAccessService.forbidden()).when(access).requireReader(student,COURSE);
        var historical=reader.detail(student,id);
        assertTrue(historical.assessment().archived());assertEquals(1,historical.attempts().size());
        doThrow(new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)).when(access).requireReader(student,COURSE);
        status(503,()->reader.detail(student,id));
    }
    @Test void attemptDeadlinesAndAllowanceAreEnforcedAndFinalizationUsesSavedAnswers(){
        int id=author.create(teacher,COURSE,module,settings("Timed",0,true,clock.instant().minusSeconds(60),clock.instant().plusSeconds(60),1,1)).id();
        jdbc.update("UPDATE student_classes SET enrollment_status='REJECTED' WHERE class_id=? AND student_id=?",COURSE,STUDENT);
        status(403,()->service.start(student,id,UUID.randomUUID().toString()));
        jdbc.update("UPDATE student_classes SET enrollment_status='CONFIRMED' WHERE class_id=? AND student_id=?",COURSE,STUDENT);
        status(400,()->service.start(student,id,null));
        status(400,()->service.start(student,id,"1-1-1-1-1"));
        var start=service.start(student,id,UUID.randomUUID().toString());
        String aid=start.attemptId(),qid=start.questions().getFirst().id();
        String correct=start.questions().getFirst().options().getFirst().id();
        status(400,()->service.save(student,id,aid,new AssessmentAnswersRequest(Map.of(qid,"forged"),start.revision())));
        var empty=new HashMap<String,String>();empty.put(qid,null);
        var saved=service.save(student,id,aid,new AssessmentAnswersRequest(empty,start.revision()));
        assertTrue(saved.answers().isEmpty());
        saved=service.save(student,id,aid,new AssessmentAnswersRequest(Map.of(qid," "),saved.revision()));
        saved=service.save(student,id,aid,new AssessmentAnswersRequest(Map.of(qid,correct),saved.revision()));
        final long revision=saved.revision();
        status(409,()->service.submit(student,id,aid,new AssessmentAnswersRequest(Map.of(),revision-1)));
        assertNull(attempts.finish(aid,revision-1,Map.of(),0,1,clock.instant(),clock.instant(),false));
        var laterClock=Clock.fixed(clock.instant().plusSeconds(61),ZoneOffset.UTC);
        var later=new AssessmentAttemptService(access,author,attempts,sql,modules,sync,tx,laterClock);
        var result=later.submit(student,id,aid,new AssessmentAnswersRequest(Map.of(qid,"tampered after deadline"),0));
        assertEquals("SUBMITTED",result.status());assertEquals(1,result.earnedPoints());assertEquals(clock.instant().plusSeconds(60),result.submittedAt());
        assertEquals(result.answers(),later.save(student,id,aid,new AssessmentAnswersRequest(Map.of(),0)).answers());
        status(409,()->service.start(student,id,UUID.randomUUID().toString()));
        when(access.requireEnrollment(teacher,COURSE)).thenReturn(new CourseAccessService.Actor(TEACHER,Roles.TEACHER,"token"));
        status(403,()->service.load(teacher,id,aid));
    }
    @Test void unpublishedScheduleChangesAndArchiveConflictsAreProtected(){
        int future=author.create(teacher,COURSE,module,settings("Future",0,true,clock.instant().plusSeconds(60),clock.instant().plusSeconds(3600),null,3)).id();
        status(403,()->service.start(student,future,UUID.randomUUID().toString()));
        int id=author.create(teacher,COURSE,module,input("Quiz",0,true)).id();
        var start=service.start(student,id,UUID.randomUUID().toString());
        var version=author.editor(teacher,id).assessment().version();
        status(409,()->author.update(teacher,id,settings("Changed",version,true,clock.instant().minusSeconds(120),clock.instant().plusSeconds(3600),5,3)));
        status(409,()->author.update(teacher,id,settings("Changed",version,true,clock.instant().minusSeconds(60),clock.instant().plusSeconds(7200),5,3)));
        status(409,()->author.update(teacher,id,settings("Changed",version,true,clock.instant().minusSeconds(60),clock.instant().plusSeconds(3600),10,3)));
        var saved=author.update(teacher,id,settings("Draft changes",version,false,clock.instant().minusSeconds(120),clock.instant().plusSeconds(3600),5,3));
        assertEquals("Draft changes",saved.publicationStatus());
        status(400,()->author.update(teacher,id,input("Bad version",0,true)));
        service.submit(student,id,start.attemptId(),new AssessmentAnswersRequest(Map.of(),start.revision()));
        author.update(teacher,id,input("Published",saved.version(),true));
        author.move(teacher,id,new AssessmentMoveRequest(module,destination,null));
        author.retryReference(teacher,id);
        assertNull(sql.referenceState(id).position());
        author.delete(teacher,id);
        author.retryReference(teacher,id);
        status(404,()->author.editor(teacher,id));
        status(404,()->author.update(teacher,id,input("Archived",100,true)));
        status(404,()->author.move(teacher,id,new AssessmentMoveRequest(destination,module,0)));
        status(409,()->service.start(student,id,UUID.randomUUID().toString()));
        status(404,()->author.reference(Integer.MAX_VALUE));
        status(404,()->author.stored(Integer.MAX_VALUE));
        status(404,()->author.newEditor(teacher,COURSE,"missing-module"));
    }
    @Test void duplicatePendingTimeoutAndRequirementsReconciliationAreSafe(){
        var json=new ObjectMapper();
        var enrollment=new EnrollmentService(jdbc,access,events,json,new SimpleMeterRegistry());
        var transaction=new org.springframework.transaction.support.TransactionTemplate(tx);
        int pending=STUDENT+1, other=STUDENT+2;
        when(access.requireCurrent(student)).thenReturn(new CourseAccessService.Actor(pending,Roles.STUDENT,"token"));
        status(400,()->enrollment.request(student,0));
        transaction.executeWithoutResult(s->enrollment.request(student,COURSE));
        status(409,()->transaction.executeWithoutResult(s->enrollment.request(student,COURSE)));
        jdbc.update("UPDATE enrollment_saga_state SET created_at=UTC_TIMESTAMP(6)-INTERVAL 2 MINUTE WHERE class_id=? AND student_id=?",COURSE,pending);
        transaction.executeWithoutResult(s->enrollment.timeouts());
        assertEquals("REJECTED",enrollment.mine(student,COURSE).get("status"));
        assertEquals("VALIDATION_TIMEOUT",enrollment.mine(student,COURSE).get("rejectionReason"));
        transaction.executeWithoutResult(s->enrollment.request(student,COURSE));
        jdbc.update("INSERT INTO student_classes(class_id,student_id,enrollment_status) VALUES(?,?,'CONFIRMED')",COURSE,other);
        var payload=new HashMap<String,Object>(Map.of("courseId",COURSE,"completedLearnerIds",List.of(STUDENT),"progressRevision",10));
        String notification=event("CourseRequirementsChanged",payload);
        transaction.executeWithoutResult(s->enrollment.completion(Integer.toString(COURSE),notification));
        transaction.executeWithoutResult(s->enrollment.completion(Integer.toString(COURSE),notification));
        when(access.requireCurrent(student)).thenReturn(new CourseAccessService.Actor(STUDENT,Roles.STUDENT,"token"));
        assertEquals("COMPLETED",enrollment.mine(student,COURSE).get("status"));
        when(access.requireCurrent(student)).thenReturn(new CourseAccessService.Actor(other,Roles.STUDENT,"token"));
        assertEquals("CONFIRMED",enrollment.mine(student,COURSE).get("status"));
        payload.put("completedLearnerIds",List.of(other));payload.put("progressRevision",11);
        String requirements=event("CourseRequirementsChanged",payload);
        transaction.executeWithoutResult(s->enrollment.completion(Integer.toString(COURSE),requirements));
        assertEquals("COMPLETED",enrollment.mine(student,COURSE).get("status"));
        payload=new HashMap<>(Map.of("courseId",COURSE,"learnerId",other,"progressRevision",12,"totalLessons",3,"completedLessons",2));
        String partial=event("LessonCompletionRevoked",payload);
        transaction.executeWithoutResult(s->enrollment.completion(Integer.toString(other),partial));
        assertEquals("CONFIRMED",enrollment.mine(student,COURSE).get("status"));
        payload.put("completedLessons",3);payload.put("progressRevision",13);
        String complete=event("LessonCompleted",payload);
        transaction.executeWithoutResult(s->enrollment.completion(Integer.toString(other),complete));
        assertEquals("COMPLETED",enrollment.mine(student,COURSE).get("status"));
        payload.remove("progressRevision");payload.put("completedLessons",1);
        String legacyLesson=event("LessonCompletionRevoked",payload);
        transaction.executeWithoutResult(s->enrollment.completion(Integer.toString(other),legacyLesson));
        assertEquals("COMPLETED",enrollment.mine(student,COURSE).get("status"));
        String archive=event("CourseArchived",Map.of("courseId",COURSE));
        transaction.executeWithoutResult(s->enrollment.archive(Integer.toString(COURSE),archive));
        transaction.executeWithoutResult(s->enrollment.archive(Integer.toString(COURSE),archive));
        when(access.requireCurrent(student)).thenReturn(new CourseAccessService.Actor(pending,Roles.STUDENT,"token"));
        assertEquals("COURSE_ARCHIVED",enrollment.mine(student,COURSE).get("rejectionReason"));
    }
    @Test void lastGradeCacheCannotBeOverwrittenByOlderResults(){
        int id=author.create(teacher,COURSE,module,input("Cache",0,true)).id();
        var first=service.start(student,id,UUID.randomUUID().toString());
        service.submit(student,id,first.attemptId(),new AssessmentAnswersRequest(Map.of(),first.revision()));
        var second=service.start(student,id,UUID.randomUUID().toString());
        service.submit(student,id,second.attemptId(),new AssessmentAnswersRequest(Map.of(),second.revision()));
        // Valid foreign-key identities, deliberately controlled timestamps.
        var t=clock.instant().plusSeconds(500);
        sql.cacheGrade(id,STUDENT,first.attemptId(),1,1,"new",t);
        sql.cacheGrade(id,STUDENT,second.attemptId(),0,1,"older",t.minusSeconds(1));
        assertEquals("new",jdbc.queryForObject("SELECT feedback FROM grades WHERE assessment_id=? AND student_id=?",String.class,id,STUDENT));
        var small=first.attemptId().compareTo(second.attemptId())<0?first.attemptId():second.attemptId();
        var large=small.equals(first.attemptId())?second.attemptId():first.attemptId();
        sql.cacheGrade(id,STUDENT,large,1,1,"larger",t);
        sql.cacheGrade(id,STUDENT,small,0,1,"smaller",t);
        assertEquals("larger",jdbc.queryForObject("SELECT feedback FROM grades WHERE assessment_id=? AND student_id=?",String.class,id,STUDENT));
        var updated=new Document(author.stored(id));updated.put("version",2L);
        assertTrue(content.restore(id,author.editor(teacher,id).assessment().version(),updated));
        assertFalse(content.restore(id,0L,author.stored(id)));
        assertFalse(attempts.feedback(first.attemptId(),id,STUDENT+99,"wrong owner",TEACHER,clock.instant()));
    }

}
