/** Checks the real attempt service at deadline/ownership boundaries with fixed server time. */
package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.rev.lms_backend.dto.request.AssessmentAnswersRequest;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.*;
import com.rev.lms_backend.repository.*;

import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.*;
import java.util.*;

class AssessmentAttemptServiceTest {
    CourseAccessService access;
    AssessmentAuthoringService authoring;
    AssessmentAttemptRepository attempts;
    AssessmentSqlRepository sql;
    ModuleSqlRepository modules;
    AssessmentGradeSyncService sync;
    AssessmentAttemptService service;
    Principal principal = () -> "student@example.com";
    Instant now = Instant.parse("2026-12-06T12:00:00Z");
    String id = UUID.randomUUID().toString();
    String request = UUID.randomUUID().toString();
    Document q =
            new Document("id", "question")
                    .append("prompt", "Choose")
                    .append(
                            "options",
                            List.of(
                                    new Document("id", "right").append("label", "Right"),
                                    new Document("id", "wrong").append("label", "Wrong")))
                    .append("correct_option_id", "right");
    Document assessment;

    @BeforeEach
    void setup() {
        access = mock(CourseAccessService.class);
        authoring = mock(AssessmentAuthoringService.class);
        attempts = mock(AssessmentAttemptRepository.class);
        sql = mock(AssessmentSqlRepository.class);
        modules = mock(ModuleSqlRepository.class);
        sync = mock(AssessmentGradeSyncService.class);
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        service =
                new AssessmentAttemptService(
                        access,
                        authoring,
                        attempts,
                        sql,
                        modules,
                        sync,
                        manager,
                        Clock.fixed(now, ZoneOffset.UTC));
        Users user = new Users();
        user.setUserId(31);
        user.setRoles(Roles.STUDENT);
        when(access.requireCurrent(principal)).thenReturn(user);
        when(authoring.reference(7))
                .thenReturn(new AssessmentReference(7, 2, "module", "Quiz", "", false));
        assessment =
                new Document("assessment_id", 7)
                        .append("class_id", 2)
                        .append("module_id", "module")
                        .append("assessment_name", "Quiz")
                        .append("description", "")
                        .append("version", 1)
                        .append("fixed_questions", List.of(q))
                        .append("bank_enabled", false)
                        .append("bank_questions", List.of())
                        .append("bank_draw_count", 0)
                        .append("start_at", Date.from(now.minusSeconds(3600)))
                        .append("due_by", Date.from(now.plusSeconds(3600)))
                        .append("time_limit_minutes", 10)
                        .append("max_attempts", 3);
        when(authoring.published(7)).thenReturn(assessment);
        when(sql.lockEnrollment(2, 31)).thenReturn(true);
    }

    Document active(Instant deadline) {
        return new Document("_id", id)
                .append("assessment_id", 7)
                .append("student_id", 31)
                .append("class_id", 2)
                .append("module_id", "module")
                .append("title", "Quiz")
                .append("description", "")
                .append("status", "IN_PROGRESS")
                .append("started_at", Date.from(now.minusSeconds(100)))
                .append("deadline_at", Date.from(deadline))
                .append("snapshot", new Document("question", List.of(q)).append("version", 1))
                .append("answers", new Document("question", "right"))
                .append("answer_revision", 2)
                .append("total_points", 1)
                .append("feedback", "");
    }

    @Test
    void allowanceIsPerAssessmentAndReservesServerDeadline() {
        when(attempts.count(7, 31)).thenReturn(2L);
        var response = service.start(principal, 7, request);
        assertEquals(now.plusSeconds(600), response.deadlineAt());
        verify(attempts, atLeastOnce()).count(7, 31);
        verify(attempts)
                .insert(
                        argThat(
                                a ->
                                        a.getInteger("assessment_id") == 7
                                                && a.getInteger("student_id") == 31
                                                && a.getDate("started_at")
                                                        .toInstant()
                                                        .equals(now)));
        assertNotEquals(request, response.attemptId());
        assertEquals(1, response.questions().size());
    }

    @Test
    void replayResumesSameAttemptWithoutAnotherReservation() {
        Document current = active(now.plusSeconds(50));
        when(attempts.byRequest(7, 31, request)).thenReturn(current);
        assertEquals(id, service.start(principal, 7, request).attemptId());
        verify(attempts, never()).insert(any());
    }

    @Test
    void exhaustedAssessmentDoesNotCreateAttempt() {
        when(attempts.count(7, 31)).thenReturn(3L);
        assertThrows(ResponseStatusException.class, () -> service.start(principal, 7, request));
        verify(attempts, never()).insert(any());
    }

    @Test
    void futureWindowDoesNotReserveAnAttempt() {
        assessment.put("start_at", Date.from(now.plusSeconds(1)));
        assertThrows(ResponseStatusException.class, () -> service.start(principal, 7, request));
        verify(attempts, never()).insert(any());
    }

    @Test
    void latePayloadCannotChangeSavedAnswers() {
        Document current = active(now.minusSeconds(1));
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        Document finished = new Document(current);
        finished.put("status", "SUBMITTED");
        finished.put("earned_points", 1);
        finished.put("submitted_at", current.getDate("deadline_at"));
        when(attempts.finish(eq(id), eq(2L), anyMap(), anyInt(), eq(1), any(), any(), eq(true)))
                .thenReturn(finished);
        var response =
                service.submit(
                        principal,
                        7,
                        id,
                        new AssessmentAnswersRequest(Map.of("question", "wrong"), 2));
        assertEquals(1, response.earnedPoints());
        assertEquals("right", response.answers().get("question"));
        verify(attempts)
                .finish(id, 2L, Map.of("question", "right"), 1, 1, now.minusSeconds(1), now, true);
        verify(sync).sync(finished);
    }

    @Test
    void teachersCannotConsumeStudentAttempts() {
        Users teacher = new Users();
        teacher.setUserId(11);
        teacher.setRoles(Roles.TEACHER);
        when(access.requireCurrent(principal)).thenReturn(teacher);
        assertThrows(ResponseStatusException.class, () -> service.start(principal, 7, request));
        verifyNoInteractions(attempts);
    }

    @Test
    void anotherStudentsAttemptCannotBeLoaded() {
        assertThrows(ResponseStatusException.class, () -> service.load(principal, 7, id));
        verify(attempts).owned(id, 7, 31);
        verify(attempts, never()).find(any());
    }

    @Test
    void staleAnswerRevisionReturnsConflictInsteadOfReplacingNewerAnswers() {
        Document current = active(now.plusSeconds(90));
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        assertThrows(
                ResponseStatusException.class,
                () ->
                        service.save(
                                principal,
                                7,
                                id,
                                new AssessmentAnswersRequest(Map.of("question", "wrong"), 1)));
        verify(attempts).saveAnswers(id, 31, 1, Map.of("question", "wrong"), now);
    }

    @Test
    void startRequiresAStudentValidRequestIdAndEnrollment() {
        var invalidId = assertThrows(ResponseStatusException.class,
                () -> service.start(principal, 7, "not-a-uuid"));
        assertEquals(400, invalidId.getStatusCode().value());

        when(sql.lockEnrollment(2, 31)).thenReturn(false);
        var notEnrolled = assertThrows(ResponseStatusException.class,
                () -> service.start(principal, 7, request));
        assertEquals(403, notEnrolled.getStatusCode().value());
        verify(attempts, never()).insert(any());
    }

    @Test
    void activeAttemptIsResumedWithoutConsumingAnotherAttempt() {
        Document current = active(now.plusSeconds(50));
        when(attempts.active(7, 31)).thenReturn(current);

        var response = service.start(principal, 7, request);

        assertEquals(id, response.attemptId());
        verify(attempts, never()).insert(any());
        verify(attempts).count(7, 31);
    }

    @Test
    void deletedOrExpiredAssessmentsCannotBeStarted() {
        when(authoring.reference(7))
                .thenReturn(
                                new AssessmentReference(7, 2, "module", "Quiz", "", false),
                                new AssessmentReference(7, 2, "module", "Quiz", "", true));
        var deleted = assertThrows(ResponseStatusException.class,
                () -> service.start(principal, 7, request));
        assertEquals(409, deleted.getStatusCode().value());

        when(authoring.reference(7))
                .thenReturn(new AssessmentReference(7, 2, "module", "Quiz", "", false));
        assessment.put("due_by", Date.from(now.minusSeconds(1)));
        var expired = assertThrows(ResponseStatusException.class,
                () -> service.start(principal, 7, UUID.randomUUID().toString()));
        assertEquals(403, expired.getStatusCode().value());
        verify(attempts, never()).insert(any());
    }

    @Test
    void saveRejectsUnknownQuestionsAndForgedOptions() {
        Document current = active(now.plusSeconds(90));
        when(attempts.owned(id, 7, 31)).thenReturn(current);

        var unknownQuestion = assertThrows(ResponseStatusException.class,
                () -> service.save(principal, 7, id,
                                new AssessmentAnswersRequest(Map.of("forged", "right"), 2)));
        assertEquals(400, unknownQuestion.getStatusCode().value());

        var unknownOption = assertThrows(ResponseStatusException.class,
                () -> service.save(principal, 7, id,
                                new AssessmentAnswersRequest(Map.of("question", "forged"), 2)));
        assertEquals(400, unknownOption.getStatusCode().value());
        verify(attempts, never()).saveAnswers(anyString(), anyInt(), anyLong(), anyMap(), any());
    }

    @Test
    void saveIgnoresBlankAnswersAndReturnsThePersistedRevision() {
        Document current = active(now.plusSeconds(90));
        Document saved = active(now.plusSeconds(90));
        saved.put("answer_revision", 3);
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        when(attempts.saveAnswers(id, 31, 2, Map.of(), now)).thenReturn(saved);

        var response = service.save(principal, 7, id,
                new AssessmentAnswersRequest(Map.of("question", "  "), 2));

        assertEquals(3, response.revision());
        verify(attempts).saveAnswers(id, 31, 2, Map.of(), now);
    }

    @Test
    void saveTreatsNullAnswerMapsAndNullChoicesAsUnanswered() {
        Document current = active(now.plusSeconds(90));
        Document saved = active(now.plusSeconds(90));
        saved.put("answer_revision", 3);
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        when(attempts.saveAnswers(id, 31, 2, Map.of(), now)).thenReturn(saved);

        assertEquals(3, service.save(principal, 7, id,
                new AssessmentAnswersRequest(null, 2)).revision());

        Map<String, String> nullChoice = new HashMap<>();
        nullChoice.put("question", null);
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        when(attempts.saveAnswers(id, 31, 2, Map.of(), now)).thenReturn(saved);
        assertEquals(3, service.save(principal, 7, id,
                new AssessmentAnswersRequest(nullChoice, 2)).revision());
        verify(attempts, times(2)).saveAnswers(id, 31, 2, Map.of(), now);
    }

    @Test
    void saveAfterSubmissionReturnsTheFinalResultWithoutWritingAnswers() {
        Document submitted = active(now.plusSeconds(90));
        submitted.put("status", "SUBMITTED");
        submitted.put("earned_points", 1);
        submitted.put("submitted_at", Date.from(now));
        when(attempts.owned(id, 7, 31)).thenReturn(submitted);

        var response = service.save(principal, 7, id,
                new AssessmentAnswersRequest(Map.of("question", "wrong"), 2));

        assertEquals("SUBMITTED", response.status());
        verify(attempts, never()).saveAnswers(anyString(), anyInt(), anyLong(), anyMap(), any());
    }

    @Test
    void failedAtomicSaveReloadsAttemptAndConflictsWhenStillActive() {
        Document current = active(now.plusSeconds(90));
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        when(attempts.saveAnswers(id, 31, 2, Map.of("question", "wrong"), now)).thenReturn(null);

        var error = assertThrows(ResponseStatusException.class,
                () -> service.save(principal, 7, id,
                                new AssessmentAnswersRequest(Map.of("question", "wrong"), 2)));

        assertEquals(409, error.getStatusCode().value());
        verify(attempts, times(2)).owned(id, 7, 31);
    }

    @Test
    void failedAtomicSaveReturnsTheOtherRequestSubmission() {
        Document current = active(now.plusSeconds(90));
        Document submitted = active(now.plusSeconds(90));
        submitted.put("status", "SUBMITTED");
        submitted.put("earned_points", 1);
        when(attempts.owned(id, 7, 31)).thenReturn(current, submitted);
        when(attempts.saveAnswers(id, 31, 2, Map.of("question", "wrong"), now))
                .thenReturn(null);

        var response = service.save(principal, 7, id,
                new AssessmentAnswersRequest(Map.of("question", "wrong"), 2));

        assertEquals("SUBMITTED", response.status());
        verify(attempts, times(2)).owned(id, 7, 31);
    }

    @Test
    void successfulManualSubmissionGradesAndSynchronizesOnce() {
        Document current = active(now.plusSeconds(90));
        Document finished = new Document(current);
        finished.put("status", "SUBMITTED");
        finished.put("earned_points", 1);
        finished.put("submitted_at", Date.from(now));
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        when(attempts.finish(eq(id), eq(2L), anyMap(), eq(1), eq(1),
                eq(now), eq(now), eq(false))).thenReturn(finished);

        var response = service.submit(principal, 7, id,
                new AssessmentAnswersRequest(Map.of("question", "right"), 2));

        assertEquals("SUBMITTED", response.status());
        assertEquals(1, response.earnedPoints());
        verify(sync).sync(finished);
    }

    @Test
    void staleManualSubmissionCannotFinishANewerAnswerRevision() {
        Document current = active(now.plusSeconds(90));
        current.put("answer_revision", 3);
        when(attempts.owned(id, 7, 31)).thenReturn(current);

        var error = assertThrows(ResponseStatusException.class,
                () -> service.submit(principal, 7, id,
                        new AssessmentAnswersRequest(Map.of("question", "right"), 2)));

        assertEquals(409, error.getStatusCode().value());
        verify(attempts, never()).finish(anyString(), anyLong(), anyMap(),
                anyInt(), anyInt(), any(), any(), anyBoolean());
    }

    @Test
    void finalizationReportsDeletedAttemptsAndExhaustedCompareAndSetRetries() {
        Document current = active(now.plusSeconds(90));
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        when(attempts.finish(eq(id), eq(2L), anyMap(), eq(1), eq(1),
                eq(now), eq(now), eq(false))).thenReturn(null);
        when(attempts.find(id)).thenReturn(null);
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> service.submit(principal, 7, id,
                        new AssessmentAnswersRequest(Map.of("question", "right"), 2)))
                .getStatusCode().value());

        clearInvocations(attempts);
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        when(attempts.find(id)).thenReturn(current, current, current, current);
        when(attempts.finish(eq(id), eq(2L), anyMap(), eq(1), eq(1),
                eq(now), eq(now), eq(false))).thenReturn(null, null, null, null);
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> service.submit(principal, 7, id,
                        new AssessmentAnswersRequest(Map.of("question", "right"), 2)))
                .getStatusCode().value());
        verify(attempts, times(4)).finish(eq(id), eq(2L), anyMap(), eq(1), eq(1),
                eq(now), eq(now), eq(false));
    }

    @Test
    void repeatedSubmissionReturnsExistingGradeAndSyncFailureIsRetryable() {
        Document submitted = active(now.plusSeconds(90));
        submitted.put("status", "SUBMITTED");
        submitted.put("earned_points", 1);
        when(attempts.owned(id, 7, 31)).thenReturn(submitted);
        doThrow(new IllegalStateException("SQL unavailable")).when(sync).sync(submitted);

        var response = service.submit(principal, 7, id,
                new AssessmentAnswersRequest(Map.of(), 2));

        assertEquals("SUBMITTED", response.status());
        verify(sync).sync(submitted);
        verify(attempts, never()).finish(anyString(), anyLong(), anyMap(),
                anyInt(), anyInt(), any(), any(), anyBoolean());
    }

    @Test
    void expiredAttemptReadFinalizesFromServerSavedAnswers() {
        Document current = active(now.minusSeconds(1));
        Document finished = new Document(current);
        finished.put("status", "SUBMITTED");
        finished.put("earned_points", 1);
        finished.put("submitted_at", current.getDate("deadline_at"));
        when(attempts.owned(id, 7, 31)).thenReturn(current);
        when(attempts.finish(eq(id), eq(2L), anyMap(), eq(1), eq(1),
                eq(now.minusSeconds(1)), eq(now), eq(true))).thenReturn(finished);

        var response = service.load(principal, 7, id);

        assertEquals("SUBMITTED", response.status());
        verify(attempts).finish(id, 2L, Map.of("question", "right"), 1, 1,
                now.minusSeconds(1), now, true);
    }

    @Test
    void malformedAndMissingOwnedAttemptIdsAreRejected() {
        var malformed = assertThrows(ResponseStatusException.class,
                () -> service.load(principal, 7, "bad-id"));
        assertEquals(400, malformed.getStatusCode().value());

        when(attempts.owned(id, 7, 31)).thenReturn(null);
        var missing = assertThrows(ResponseStatusException.class,
                () -> service.load(principal, 7, id));
        assertEquals(404, missing.getStatusCode().value());
    }
}
