package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.rev.lms_backend.dto.request.AssessmentFeedbackRequest;
import com.rev.lms_backend.dto.response.AssessmentAttemptResponse;
import com.rev.lms_backend.dto.response.AssessmentSummary;
import com.rev.lms_backend.model.AssessmentReference;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.AssessmentAttemptRepository;
import com.rev.lms_backend.repository.AssessmentSqlRepository;
import java.security.Principal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class AssessmentRosterServiceTest {

    private final CourseAccessService access = mock(CourseAccessService.class);
    private final AssessmentAuthoringService authoring = mock(AssessmentAuthoringService.class);
    private final AssessmentSqlRepository sql = mock(AssessmentSqlRepository.class);
    private final AssessmentAttemptRepository attempts = mock(AssessmentAttemptRepository.class);
    private final AssessmentAttemptService service = mock(AssessmentAttemptService.class);
    private final AssessmentReaderService reader = mock(AssessmentReaderService.class);
    private final AssessmentGradeSyncService sync = mock(AssessmentGradeSyncService.class);
    private final Principal principal = () -> "teacher@example.com";
    private final Instant now = Instant.parse("2026-12-07T12:00:00Z");
    private AssessmentRosterService roster;
    private Document assessment;
    private AssessmentSummary summary;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.reset(access, authoring, sql, attempts, service, reader, sync);
        roster = new AssessmentRosterService(
                access, authoring, sql, attempts, service, reader, sync,
                Clock.fixed(now, ZoneOffset.UTC));
        when(authoring.reference(7))
                .thenReturn(new AssessmentReference(7, 2, "module", "Quiz", "", false));
        Users teacher = new Users();
        teacher.setUserId(11);
        when(access.requireManager(principal, 2)).thenReturn(teacher);
        assessment = new Document("assessment_id", 7).append("max_attempts", 2);
        when(authoring.published(7)).thenReturn(assessment);
        summary = new AssessmentSummary(7, 2, "module", "Quiz", "", now,
                now.plusSeconds(60), null, 2, 1, 2, null, null,
                false, false, 1, "Published");
        when(reader.summary(eq(assessment), any())).thenReturn(summary);
        when(service.expireIfNeeded(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void rosterShowsStudentsWithoutAttemptsAndSeparatesSubmittedFromActiveAttempts() {
        Document submitted = new Document("student_id", 4).append("status", "SUBMITTED");
        Document active = new Document("student_id", 5).append("status", "IN_PROGRESS");
        when(attempts.forAssessment(7)).thenReturn(List.of(submitted, active));
        when(sql.roster(2)).thenReturn(List.of(
                Map.of("id", 3, "name", "No Attempt", "email", "none@example.com"),
                Map.of("id", 4, "name", "Submitted", "email", "done@example.com"),
                Map.of("id", 5, "name", "Active", "email", "active@example.com")));
        when(service.response(any(), eq(assessment))).thenReturn(attemptResponse());

        var result = roster.roster(principal, 7);

        assertEquals(summary, result.assessment());
        assertEquals(3, result.students().size());
        assertEquals(2, result.students().getFirst().attemptsRemaining());
        assertFalse(result.students().getFirst().completed());
        assertTrue(result.students().get(1).completed());
        assertFalse(result.students().get(1).inProgress());
        assertTrue(result.students().get(2).inProgress());
        assertEquals(1, result.students().get(1).attemptsRemaining());
    }

    @Test
    void feedbackValidatesLengthAndAttemptOwnership() {
        var tooLong = assertThrows(ResponseStatusException.class,
                () -> roster.feedback(principal, 7,
                        new AssessmentFeedbackRequest(4, "attempt", "x".repeat(2001))));
        assertEquals(HttpStatus.BAD_REQUEST, tooLong.getStatusCode());

        when(attempts.feedback(eq("attempt"), eq(7), eq(4), eq("note"), eq(11), eq(now)))
                .thenReturn(false);
        var missing = assertThrows(ResponseStatusException.class,
                () -> roster.feedback(principal, 7,
                        new AssessmentFeedbackRequest(4, "attempt", " note ")));
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
    }

    @Test
    void savedFeedbackIsTrimmedAndSyncFailureCanBeRetried() {
        when(attempts.feedback(eq("attempt"), eq(7), eq(4), eq("note"), eq(11), eq(now)))
                .thenReturn(true);
        Document attempt = new Document("_id", "attempt");
        when(attempts.find("attempt")).thenReturn(attempt);
        doThrow(new IllegalStateException("SQL unavailable")).when(sync).sync(attempt);

        roster.feedback(principal, 7,
                new AssessmentFeedbackRequest(4, "attempt", " note "));

        org.mockito.Mockito.verify(attempts)
                .feedback("attempt", 7, 4, "note", 11, now);
        org.mockito.Mockito.verify(sync).sync(attempt);
    }

    private static AssessmentAttemptResponse attemptResponse() {
        return new AssessmentAttemptResponse(
                "attempt", 7, 2, "module", "Quiz", "", "SUBMITTED",
                null, null, null, null, 0, List.of(), Map.of(),
                1, 1, "", 1);
    }
}
