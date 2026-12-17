package com.rev.lms_backend.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.rev.lms_backend.dto.request.AssessmentAnswersRequest;
import com.rev.lms_backend.dto.request.AssessmentFeedbackRequest;
import com.rev.lms_backend.dto.request.AssessmentMoveRequest;
import com.rev.lms_backend.dto.request.AssessmentSaveRequest;
import com.rev.lms_backend.dto.request.AssessmentStartRequest;
import com.rev.lms_backend.dto.response.AssessmentAttemptResponse;
import com.rev.lms_backend.dto.response.AssessmentDetailResponse;
import com.rev.lms_backend.dto.response.AssessmentEditorResponse;
import com.rev.lms_backend.dto.response.AssessmentRosterResponse;
import com.rev.lms_backend.dto.response.AssessmentSummary;
import com.rev.lms_backend.service.AssessmentAttemptService;
import com.rev.lms_backend.service.AssessmentAuthoringService;
import com.rev.lms_backend.service.AssessmentCatalogService;
import com.rev.lms_backend.service.AssessmentReaderService;
import com.rev.lms_backend.service.AssessmentRosterService;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AssessmentControllersTest {
    private final Principal principal = () -> "teacher@example.com";

    @Test
    void studentAssessmentEndpointsDelegateTheirPathAndRequestData() {
        AssessmentCatalogService catalog = mock(AssessmentCatalogService.class);
        AssessmentReaderService reader = mock(AssessmentReaderService.class);
        AssessmentAttemptService attempts = mock(AssessmentAttemptService.class);
        AssessmentController controller = new AssessmentController(catalog, reader, attempts);
        AssessmentDetailResponse detail = new AssessmentDetailResponse(null, List.of());
        AssessmentAttemptResponse attempt = mock(AssessmentAttemptResponse.class);
        Map<String, Object> preview = Map.of("preview", true);
        AssessmentAnswersRequest answers = new AssessmentAnswersRequest(Map.of("q1", "a1"), 3);

        when(catalog.courses()).thenReturn(List.of());
        when(reader.detail(principal, 7)).thenReturn(detail);
        when(reader.preview(principal, 7)).thenReturn(preview);
        when(attempts.start(principal, 7, "request")).thenReturn(attempt);
        when(attempts.load(principal, 7, "attempt")).thenReturn(attempt);
        when(attempts.save(principal, 7, "attempt", answers)).thenReturn(attempt);
        when(attempts.submit(principal, 7, "attempt", answers)).thenReturn(attempt);

        assertTrue(controller.courses().isEmpty());
        controller.enroll(principal, 2);
        assertSame(detail, controller.detail(principal, 7));
        assertEquals(preview, controller.preview(principal, 7));
        assertSame(attempt, controller.start(principal, 7, new AssessmentStartRequest("request")));
        assertSame(attempt, controller.attempt(principal, 7, "attempt"));
        assertSame(attempt, controller.answers(principal, 7, "attempt", answers));
        assertSame(attempt, controller.submit(principal, 7, "attempt", answers));

        verify(catalog).enroll(principal, 2);
        verify(attempts).save(principal, 7, "attempt", answers);
        verify(attempts).submit(principal, 7, "attempt", answers);
    }

    @Test
    void managerAssessmentEndpointsDelegateAllAuthoringAndRosterOperations() {
        AssessmentAuthoringService authoring = mock(AssessmentAuthoringService.class);
        AssessmentRosterService rosters = mock(AssessmentRosterService.class);
        AssessmentManagementController controller =
                new AssessmentManagementController(authoring, rosters);
        AssessmentEditorResponse editor = mock(AssessmentEditorResponse.class);
        AssessmentSummary summary = mock(AssessmentSummary.class);
        AssessmentRosterResponse roster = mock(AssessmentRosterResponse.class);
        AssessmentSaveRequest save = new AssessmentSaveRequest(
                "Quiz", "", null, null, null, 2, List.of(), false, 0,
                List.of(), false, 1L);
        AssessmentMoveRequest move = new AssessmentMoveRequest("source", "target", 0);
        AssessmentFeedbackRequest feedback =
                new AssessmentFeedbackRequest(4, "attempt", "Good work");

        when(authoring.newEditor(principal, 2, "module")).thenReturn(editor);
        when(authoring.editor(principal, 7)).thenReturn(editor);
        when(authoring.create(principal, 2, "module", save)).thenReturn(summary);
        when(authoring.update(principal, 7, save)).thenReturn(summary);
        when(rosters.roster(principal, 7)).thenReturn(roster);

        assertSame(editor, controller.newEditor(principal, 2, "module"));
        assertSame(summary, controller.create(principal, 2, "module", save));
        assertSame(editor, controller.editor(principal, 7));
        assertSame(summary, controller.update(principal, 7, save));
        controller.delete(principal, 7);
        controller.move(principal, 7, move);
        assertSame(roster, controller.students(principal, 7));
        controller.feedback(principal, 7, feedback);

        verify(authoring).delete(principal, 7);
        verify(authoring).move(principal, 7, move);
        verify(rosters).feedback(principal, 7, feedback);
    }
}
