package com.rev.lms.enrollmentassessment.service;
import com.rev.lms.enrollmentassessment.dto.request.*;
import com.rev.lms.enrollmentassessment.dto.response.*;
import com.rev.lms.enrollmentassessment.model.AssessmentReference;
import com.rev.lms.enrollmentassessment.repository.*;
import com.rev.lms.enrollmentassessment.enums.Roles;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.security.Principal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AssessmentRosterAndSamplesTest {
    final Principal manager=mock(Principal.class);
    final CourseAccessService access=mock(CourseAccessService.class);
    final AssessmentAuthoringService author=mock(AssessmentAuthoringService.class);
    final AssessmentSqlRepository sql=mock(AssessmentSqlRepository.class);
    final AssessmentAttemptRepository attempts=mock(AssessmentAttemptRepository.class);
    final AssessmentAttemptService service=mock(AssessmentAttemptService.class);
    final AssessmentReaderService reader=mock(AssessmentReaderService.class);
    final AssessmentGradeSyncService sync=mock(AssessmentGradeSyncService.class);
    final Clock clock=Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"),ZoneOffset.UTC);
    final String module=UUID.randomUUID().toString();
    final Document assessment=new Document("assessment_id",7).append("max_attempts",3);
    final CourseAccessService.Actor actor=new CourseAccessService.Actor(11,Roles.TEACHER,"token");
    @BeforeEach void setup(){
        when(author.reference(7)).thenReturn(new AssessmentReference(7,2,module,"Quiz","Description",false));
        when(access.requireManager(manager,2)).thenReturn(actor);when(access.requireEditor(manager,2)).thenReturn(actor);
        when(author.published(7)).thenReturn(assessment);
    }
    AssessmentRosterService roster(String url){return new AssessmentRosterService(access,author,sql,attempts,service,reader,sync,clock,url);}
    void status(int code,Runnable work){assertEquals(code,assertThrows(ResponseStatusException.class,work::run).getStatusCode().value());}
    @Test void rosterIncludesCompletedActiveAndNotStartedLearners()throws Exception{
        try(var http=new LocalServiceHttpFixture()){
            http.body.set("[{\"userId\":31,\"name\":\"Learner One\",\"email\":\"one@example.invalid\"},{\"userId\":32,\"name\":\"Learner Two\",\"email\":\"two@example.invalid\"}]");
            when(sql.roster(2)).thenReturn(List.of(Map.of("id",31,"name","Student #31"),Map.of("id",32,"name","Student #32"),Map.of("id",33,"name","Student #33")));
            var done=new Document("student_id",31).append("status","SUBMITTED");
            var active=new Document("student_id",32).append("status","IN_PROGRESS");
            when(attempts.forAssessment(7)).thenReturn(List.of(done,active));
            when(service.expireIfNeeded(any())).thenAnswer(i->i.getArgument(0));
            when(service.response(any(),eq(assessment))).thenReturn(mock(AssessmentAttemptResponse.class));
            when(reader.summary(eq(assessment),eq(List.of()))).thenReturn(mock(AssessmentSummary.class));
            var result=roster(http.url()).roster(manager,7).students();
            assertEquals(3,result.size());assertEquals("Learner One",result.get(0).name());assertEquals("one@example.invalid",result.get(0).email());
            assertTrue(result.get(0).completed());assertFalse(result.get(0).inProgress());assertEquals(2,result.get(0).attemptsRemaining());
            assertFalse(result.get(1).completed());assertTrue(result.get(1).inProgress());
            assertEquals("Student #33",result.get(2).name());assertEquals("",result.get(2).email());assertEquals(3,result.get(2).attemptsRemaining());
            assertEquals("Bearer token",http.bearer.get());
            assertEquals("/api/auth/directory/courses/2/roster",http.path.get());
        }
    }
    @Test void validatesFeedbackAndRetriesSyncWithoutLosingIt(){
        var service=roster("http://127.0.0.1:1");
        String id=UUID.randomUUID().toString();
        status(400,()->service.feedback(manager,7,new AssessmentFeedbackRequest(31,id,"x".repeat(2001))));
        status(404,()->service.feedback(manager,7,new AssessmentFeedbackRequest(31,id,"Comment")));
        when(attempts.feedback(eq(id),eq(7),eq(31),anyString(),eq(11),eq(clock.instant()))).thenReturn(true);
        var doc=new Document("_id",id);when(attempts.find(id)).thenReturn(doc);
        service.feedback(manager,7,new AssessmentFeedbackRequest(31,id,null));
        verify(attempts).feedback(id,7,31,"",11,clock.instant());verify(sync).sync(doc);
        doThrow(new IllegalStateException("transient")).when(sync).sync(doc);
        assertDoesNotThrow(()->service.feedback(manager,7,new AssessmentFeedbackRequest(31,id,"  Great  ")));
        verify(attempts).feedback(id,7,31,"Great",11,clock.instant());
    }
    @Test void sampleQuestionsAppendToDraftWithoutPublishing()throws Exception{
        try(var http=new LocalServiceHttpFixture()){
            var generator=new AssessmentAiService(author,access,http.url());
            var summary=new AssessmentSummary(7,2,module,"Quiz","desc",clock.instant(),clock.instant().plusSeconds(600),5,3,1,3,null,null,false,false,2,"Published");
            var q=new AssessmentBankQuestion("old","Existing",List.of(new AssessmentOption("a","A"),new AssessmentOption("b","B")),"a");
            var bank=new AssessmentBankQuestion("bank","Bank question",List.of(new AssessmentOption("c","C"),new AssessmentOption("d","D")),"c");
            var current=new AssessmentEditorResponse(summary,"Module",List.of(q),true,1,List.of(bank),"Published",true);
            when(author.editor(manager,7)).thenReturn(current);
            when(author.update(eq(manager),eq(7),any())).thenReturn(summary);
            var lesson=UUID.randomUUID().toString();
            for(int n:List.of(0,11))status(400,()->generator.draft(manager,7,lesson,n));
            status(400,()->generator.draft(manager,7,"invalid",1));
            http.body.set("{\"courseId\":3,\"content\":{}}");
            status(403,()->generator.draft(manager,7,lesson,1));
            http.body.set("{\"courseId\":2}");
            status(400,()->generator.draft(manager,7,lesson,1));
            http.body.set("{\"courseId\":2,\"content\":{\"name\":\"Lesson\"}}");
            assertSame(current,generator.draft(manager,7,lesson,2));
            var capture=org.mockito.ArgumentCaptor.forClass(AssessmentSaveRequest.class);
            verify(author).update(eq(manager),eq(7),capture.capture());
            var saved=capture.getValue();
            assertFalse(saved.publish());assertEquals(2L,saved.version());assertEquals(3,saved.fixedQuestions().size());
            assertEquals("old",saved.fixedQuestions().getFirst().id());
            assertEquals(1,saved.bankQuestions().size());
            for(var generated:saved.fixedQuestions().subList(1,3)){
                assertTrue(generated.prompt().contains("Sample draft"));
                assertEquals(4,generated.options().size());
                assertTrue(generated.options().stream().anyMatch(option->option.id().equals(generated.correctOptionId())));
            }
        }
    }
}
