package com.rev.lms.enrollmentassessment.service;
import com.rev.lms.enrollmentassessment.dto.request.*;
import com.rev.lms.enrollmentassessment.dto.response.ModuleSummary;
import com.rev.lms.enrollmentassessment.model.AssessmentReference;
import com.rev.lms.enrollmentassessment.enums.Roles;
import com.rev.lms.enrollmentassessment.repository.*;
import org.junit.jupiter.api.*;
import org.bson.Document;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AssessmentAuthoringRollbackTest {
    final Principal p=mock(Principal.class);
    final String module=UUID.randomUUID().toString();
    final String target=UUID.randomUUID().toString();
    final Clock clock=Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"),ZoneOffset.UTC);
    final CourseAccessService access=mock(CourseAccessService.class);
    final ModuleSqlRepository modules=mock(ModuleSqlRepository.class);
    final AssessmentSqlRepository sql=mock(AssessmentSqlRepository.class);
    final AssessmentContentRepository content=mock(AssessmentContentRepository.class);
    final AssessmentAttemptRepository attempts=mock(AssessmentAttemptRepository.class);
    final EnrollmentEvents events=mock(EnrollmentEvents.class);
    final AssessmentModuleGuard guard=mock(AssessmentModuleGuard.class);
    final PlatformTransactionManager tx=mock(PlatformTransactionManager.class);
    final AssessmentPublicationService publication=new AssessmentPublicationService(clock);
    final AssessmentAuthoringService author=new AssessmentAuthoringService(access,modules,sql,content,attempts,tx,clock,publication,events,guard);
    Document root;
    AssessmentSaveRequest request(Long version,boolean publish){
        return new AssessmentSaveRequest("Quiz","Description",clock.instant(),clock.instant().plusSeconds(60),null,3,
            List.of(new AssessmentQuestionInput("q","Prompt",List.of(new AssessmentOptionInput("a","A"),new AssessmentOptionInput("b","B")),"a")),false,0,List.of(),publish,version);
    }
    @BeforeEach void setup(){
        when(tx.getTransaction(any())).thenAnswer(i->new SimpleTransactionStatus());
        var actor=new CourseAccessService.Actor(11,Roles.TEACHER,"token");
        when(access.requireEditor(p,2)).thenReturn(actor);when(access.requireManager(p,2)).thenReturn(actor);
        when(sql.find(7)).thenReturn(Optional.of(new AssessmentReference(7,2,module,"Quiz","Description",false)));
        when(modules.findModule(p,2,module)).thenReturn(Optional.of(new ModuleSummary(module,"Module",0,List.of())));
        when(modules.findModule(p,2,target)).thenReturn(Optional.of(new ModuleSummary(target,"Target",1,List.of())));
        when(sql.insert(eq(2),eq(module),anyString(),anyString(),eq(11))).thenReturn(7);
        root=new Document("_id",UUID.randomUUID().toString()).append("assessment_id",7).append("class_id",2).append("module_id",module).append("version",1);
        publication.setDraft(root,publication.configure(request(1L,true),null,11),true);
        when(content.find(7)).thenReturn(root);
    }
    void status(int code,Runnable work){assertEquals(code,assertThrows(ResponseStatusException.class,work::run).getStatusCode().value());}
    @Test void lostCompareAndSetNeverCommitsSqlMetadataOrEmitsReferences(){
        when(content.replace(eq(7),eq(1L),any())).thenReturn(false);
        status(409,()->author.update(p,7,request(1L,true)));
        status(409,()->author.delete(p,7));
        status(409,()->author.move(p,7,new AssessmentMoveRequest(module,target,0)));
        verify(tx,times(3)).rollback(any());
        verify(sql,never()).archive(anyInt(),anyInt());
        verify(sql,never()).move(anyInt(),anyString(),anyInt());
        verifyNoInteractions(events);
    }
    @Test void missingContentAndInvalidVersionRejectBeforePublishing(){
        status(400,()->author.update(p,7,request(null,true)));
        when(content.find(7)).thenReturn(null);
        status(404,()->author.editor(p,7));
        status(404,()->author.update(p,7,request(1L,true)));
        status(404,()->author.move(p,7,new AssessmentMoveRequest(module,target,0)));
        verifyNoInteractions(events);
    }
    @Test void draftOnlyUpdateUsesDraftMetadataAndMissingModuleIsRejected(){
        publication.setDraft(root,publication.configure(request(1L,false),null,11),false);
        root.put("published",null);root.put("published_summary",null);
        when(content.replace(eq(7),eq(1L),any())).thenReturn(true);
        assertEquals("Draft",author.update(p,7,request(1L,false)).publicationStatus());
        verify(sql).update(7,"Quiz","Description",11);
        when(modules.findModule(p,2,target)).thenReturn(Optional.empty());
        status(404,()->author.move(p,7,new AssessmentMoveRequest(module,target,0)));
        status(404,()->author.create(p,2,target,request(1L,false)));
    }

    @Test void failedCommitRollsBackNewAssessmentAndAttemptsCleanup(){
        var commitFailure=new org.springframework.transaction.TransactionSystemException("Commit failed");
        doThrow(commitFailure).when(tx).commit(any());
        assertSame(commitFailure,assertThrows(org.springframework.transaction.TransactionSystemException.class,
                ()->author.create(p,2,module,request(0L,true))));
        verify(content).removeUncommitted(anyString());
        doThrow(new IllegalStateException("Cleanup unavailable")).when(content).removeUncommitted(anyString());
        var second=assertThrows(org.springframework.transaction.TransactionSystemException.class,
                ()->author.create(p,2,module,request(0L,true)));
        assertEquals(1,second.getSuppressed().length);
    }

}
