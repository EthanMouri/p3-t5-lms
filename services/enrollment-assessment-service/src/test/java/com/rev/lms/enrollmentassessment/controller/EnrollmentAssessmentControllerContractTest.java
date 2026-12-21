package com.rev.lms.enrollmentassessment.controller;
import com.rev.lms.enrollmentassessment.service.*;
import com.rev.lms.enrollmentassessment.dto.request.*;
import com.rev.lms.enrollmentassessment.dto.response.*;
import java.security.Principal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class EnrollmentAssessmentControllerContractTest {
    final Principal p=mock(Principal.class);
    @Test void enrollmentRoutesPreserveCallerAndIdentifiers(){
        var service=mock(EnrollmentService.class);var controller=new EnrollmentController(service);
        var result=Map.<String,Object>of("status","PENDING");
        when(service.request(p,2)).thenReturn(result);assertSame(result,controller.request(p,2));
        when(service.byId(p,"2-31")).thenReturn(result);assertSame(result,controller.status(p,"2-31"));
        when(service.mine(p,2)).thenReturn(result);assertSame(result,controller.mine(p,2));
        when(service.rosterIds(p,2)).thenReturn(List.of(31));assertEquals(List.of(31),controller.rosterIds(p,2));
        when(service.enrolled(p)).thenReturn(List.of(result));assertEquals(List.of(result),controller.enrolled(p));
    }
    @Test void assessmentRoutesDelegateAndRejectIncompleteCreation(){
        var reader=mock(AssessmentReaderService.class);var attempts=mock(AssessmentAttemptService.class);var author=mock(AssessmentAuthoringService.class);
        var controller=new AssessmentController(reader,attempts,author);
        var summary=mock(AssessmentSummary.class);var result=mock(AssessmentAttemptResponse.class);
        var config=mock(AssessmentSaveRequest.class);var detail=mock(AssessmentDetailResponse.class);
        when(reader.forCourse(p,2,true)).thenReturn(Map.of(7,summary));assertEquals(Map.of(7,summary),controller.list(p,2,true));
        for(var input:List.of(new AssessmentController.CourseAssessmentRequest(null,config),new AssessmentController.CourseAssessmentRequest("module",null)))
            assertEquals(400,assertThrows(ResponseStatusException.class,()->controller.create(p,2,input)).getStatusCode().value());
        when(author.create(p,2,"module",config)).thenReturn(summary);
        assertSame(summary,controller.create(p,2,new AssessmentController.CourseAssessmentRequest("module",config)));
        when(reader.detail(p,7)).thenReturn(detail);assertSame(detail,controller.detail(p,7));
        when(reader.preview(p,7)).thenReturn(Map.of("randomized",true));assertEquals(true,controller.preview(p,7).get("randomized"));
        var input=new AssessmentStartRequest("request");
        when(attempts.start(p,7,"request")).thenReturn(result);assertSame(result,controller.start(p,7,input));
        when(attempts.load(p,7,"attempt")).thenReturn(result);assertSame(result,controller.attempt(p,7,"attempt"));
        var answers=new AssessmentAnswersRequest(Map.of("question","answer"),0);
        when(attempts.save(p,7,"attempt",answers)).thenReturn(result);assertSame(result,controller.answers(p,7,"attempt",answers));
        when(attempts.submit(p,7,"attempt",answers)).thenReturn(result);assertSame(result,controller.submit(p,7,"attempt",answers));
    }
    @Test void managerRoutesKeepIdentityAndGuardOperationsSeparate(){
        var author=mock(AssessmentAuthoringService.class);var roster=mock(AssessmentRosterService.class);var ai=mock(AssessmentAiService.class);
        var controller=new AssessmentManagementController(author,roster,ai);
        var editor=mock(AssessmentEditorResponse.class);var summary=mock(AssessmentSummary.class);
        var input=mock(AssessmentSaveRequest.class);
        when(ai.draft(p,7,"lesson",2)).thenReturn(editor);assertSame(editor,controller.draft(p,7,new AssessmentManagementController.AiRequest("lesson",2)));
        when(author.newEditor(p,2,"module")).thenReturn(editor);assertSame(editor,controller.newEditor(p,2,"module"));
        when(author.create(p,2,"module",input)).thenReturn(summary);assertSame(summary,controller.create(p,2,"module",input));
        when(author.editor(p,7)).thenReturn(editor);assertSame(editor,controller.editor(p,7));
        when(author.update(p,7,input)).thenReturn(summary);assertSame(summary,controller.update(p,7,input));
        controller.delete(p,7);verify(author).delete(p,7);
        var move=new AssessmentMoveRequest("a","b",0);controller.move(p,7,move);verify(author).move(p,7,move);
        controller.retryReference(p,7);verify(author).retryReference(p,7);
        var rows=new AssessmentRosterResponse(summary,List.of());when(roster.roster(p,7)).thenReturn(rows);assertSame(rows,controller.students(p,7));
        var feedback=new AssessmentFeedbackRequest(31,"attempt","Good");controller.feedback(p,7,feedback);verify(roster).feedback(p,7,feedback);
        var guard=mock(AssessmentModuleGuard.class);var deletion=new AssessmentModuleGuardController(guard);
        deletion.reserve(p,2,"module");deletion.release(p,2,"module");verify(guard).reserve(p,2,"module");verify(guard).release(p,2,"module");
    }
}
