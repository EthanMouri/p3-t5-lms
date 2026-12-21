package com.rev.lms.enrollmentassessment.service;
import com.rev.lms.enrollmentassessment.dto.request.AssessmentAnswersRequest;
import com.rev.lms.enrollmentassessment.enums.Roles;
import com.rev.lms.enrollmentassessment.model.AssessmentReference;
import com.rev.lms.enrollmentassessment.repository.*;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AssessmentAttemptRaceTest {
    final Principal p=mock(Principal.class);
    final String id=UUID.randomUUID().toString();
    final CourseAccessService access=mock(CourseAccessService.class);
    final AssessmentAuthoringService author=mock(AssessmentAuthoringService.class);
    final AssessmentAttemptRepository attempts=mock(AssessmentAttemptRepository.class);
    final AssessmentSqlRepository sql=mock(AssessmentSqlRepository.class);
    final AssessmentGradeSyncService sync=mock(AssessmentGradeSyncService.class);
    final PlatformTransactionManager tx=mock(PlatformTransactionManager.class);
    final Instant now=Instant.parse("2026-12-20T12:00:00Z");
    final Clock clock=Clock.fixed(now,ZoneOffset.UTC);
    final Document assessment=new Document("max_attempts",3).append("start_at",Date.from(now.minusSeconds(60))).append("due_by",Date.from(now.plusSeconds(60))).append("time_limit_minutes",1);
    AssessmentAttemptService service;
    Document current;
    @BeforeEach void setup(){
        var actor=new CourseAccessService.Actor(31,Roles.STUDENT,"token");
        when(access.requireCurrent(p)).thenReturn(actor);when(access.requireEnrollment(p,2)).thenReturn(actor);when(access.requireReader(p,2)).thenReturn(actor);
        when(author.reference(7)).thenReturn(new AssessmentReference(7,2,"module","Quiz","",false));
        when(author.published(7)).thenReturn(assessment);
        when(tx.getTransaction(any())).thenAnswer(i->new SimpleTransactionStatus());
        when(sql.lockEnrollment(2,31)).thenReturn(true);
        current=new Document("_id",id).append("assessment_id",7).append("class_id",2).append("student_id",31)
                .append("status","IN_PROGRESS").append("answer_revision",0L).append("deadline_at",Date.from(now.plusSeconds(20)))
                .append("started_at",Date.from(now.minusSeconds(40))).append("snapshot",new Document("question",List.of()))
                .append("answers",new Document());
        when(attempts.owned(id,7,31)).thenReturn(current);
        service=new AssessmentAttemptService(access,author,attempts,sql,mock(ModuleSqlRepository.class),sync,tx,clock);
    }
    void status(int expected,Runnable action){assertEquals(expected,assertThrows(ResponseStatusException.class,action::run).getStatusCode().value());}
    Document submitted(){return new Document(current).append("status","SUBMITTED").append("submitted_at",Date.from(now)).append("earned_points",0);}
    @Test void concurrentSubmissionReturnsTheWinningResultEvenWhenSyncFails(){
        var winner=submitted();
        when(attempts.find(id)).thenReturn(winner);
        doThrow(new IllegalStateException("sync down")).when(sync).sync(winner);
        assertEquals("SUBMITTED",service.submit(p,7,id,new AssessmentAnswersRequest(Map.of(),0)).status());
        verify(sync).sync(winner);
    }
    @Test void disappearedAndRepeatedlyConflictingAttemptsAreNotRecreated(){
        when(attempts.find(id)).thenReturn(null);
        status(404,()->service.submit(p,7,id,new AssessmentAnswersRequest(Map.of(),0)));
        when(attempts.find(id)).thenReturn(current);
        status(409,()->service.submit(p,7,id,new AssessmentAnswersRequest(Map.of(),0)));
        verify(attempts,times(5)).finish(eq(id),eq(0L),anyMap(),eq(0),eq(0),eq(now),eq(now),eq(false));
        verifyNoInteractions(sync);
    }
    @Test void concurrentSaveAfterSubmissionReturnsFinalState(){
        when(attempts.owned(id,7,31)).thenReturn(current,submitted());
        assertEquals("SUBMITTED",service.save(p,7,id,new AssessmentAnswersRequest(Map.of(),0)).status());
    }
    @Test void expiredLoadGradesSnapshotAndDisallowsInvalidStarts(){
        var expired=new Document(current).append("deadline_at",Date.from(now.minusSeconds(1)));
        when(attempts.owned(id,7,31)).thenReturn(expired);
        when(attempts.finish(eq(id),eq(0L),anyMap(),eq(0),eq(0),eq(now.minusSeconds(1)),eq(now),eq(true))).thenReturn(submitted());
        assertEquals("SUBMITTED",service.load(p,7,id).status());
        assessment.put("deleted_at",Date.from(now));
        status(409,()->service.start(p,7,UUID.randomUUID().toString()));
    }
}
