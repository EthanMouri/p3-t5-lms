/**
 * Checks draft visibility and private completion summaries at the actual reader-service boundary.
 */
package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.model.AssessmentReference;
import com.rev.lms_backend.repository.*;
import com.rev.lms_backend.dto.response.AssessmentAttemptResponse;

import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.*;
import java.util.*;

class AssessmentReaderServiceTest {
    final Instant now = Instant.parse("2026-12-06T12:00:00Z");
    final Principal principal = () -> "student@example.com";
    CourseAccessService access;
    AssessmentContentRepository content;
    AssessmentAttemptRepository attempts;
    AssessmentAttemptService attemptService;
    AssessmentAuthoringService authoring;
    AssessmentReaderService service;

    @BeforeEach
    void setup() {
        access = mock(CourseAccessService.class);
        content = mock(AssessmentContentRepository.class);
        attempts = mock(AssessmentAttemptRepository.class);
        attemptService = mock(AssessmentAttemptService.class);
        authoring = mock(AssessmentAuthoringService.class);
        var clock = Clock.fixed(now, ZoneOffset.UTC);
        service =
                new AssessmentReaderService(
                        access,
                        content,
                        attempts,
                        attemptService,
                        authoring,
                        clock,
                        new AssessmentPublicationService(clock));
        Users student = new Users();
        student.setUserId(31);
        student.setRoles(Roles.STUDENT);
        when(access.requireCurrent(principal)).thenReturn(student);
        when(attempts.forStudent(2, 31)).thenReturn(List.of());
    }

    Document metadata(String title) {
        return new Document("assessment_name", title)
                .append("description", "Description")
                .append("start_at", Date.from(now.minusSeconds(60)))
                .append("due_by", Date.from(now.plusSeconds(3600)))
                .append("time_limit_minutes", null)
                .append("max_attempts", 3)
                .append("question_count", 2);
    }

    Document root(int id, String status) {
        return new Document("assessment_id", id)
                .append("class_id", 2)
                .append("module_id", "module")
                .append("version", 3)
                .append("publication_status", status)
                .append("draft_summary", metadata("Draft title"))
                .append(
                        "published_summary",
                        "Draft".equals(status) ? null : metadata("Published title"));
    }

    @Test
    void publishedListHidesDraftsAndDraftTitles() {
        when(content.summaries(2)).thenReturn(List.of(root(7, "Draft changes"), root(8, "Draft")));
        var result = service.forCourse(principal, 2, false);
        assertEquals(Set.of(7), result.keySet());
        assertEquals("Published title", result.get(7).title());
        assertEquals("Published", result.get(7).publicationStatus());
    }

    @Test
    void managersSeeDraftLabelsAndDraftTitlesOnlyInEditingMode() {
        Users teacher = new Users();
        teacher.setUserId(11);
        teacher.setRoles(Roles.TEACHER);
        when(access.requireCurrent(principal)).thenReturn(teacher);
        when(content.summaries(2)).thenReturn(List.of(root(7, "Draft changes"), root(8, "Draft")));
        var result = service.forCourse(principal, 2, true);
        verify(access).requireManager(principal, 2);
        assertEquals("Draft title", result.get(7).title());
        assertEquals("Draft changes", result.get(7).publicationStatus());
        assertEquals("Draft", result.get(8).publicationStatus());
        verifyNoInteractions(attempts);
    }

    @Test
    void courseSummaryAssociatesOnlyTheMatchingAssessmentAttempt() {
        Document mine=new Document("_id","mine").append("assessment_id",7)
                .append("status","SUBMITTED").append("submitted_at",Date.from(now))
                .append("earned_points",2).append("total_points",3);
        Document other=new Document("_id","other").append("assessment_id",8)
                .append("status","IN_PROGRESS");
        when(attempts.forStudent(2,31)).thenReturn(List.of(mine,other));
        when(attemptService.expireIfNeeded(mine)).thenReturn(mine);
        when(attemptService.expireIfNeeded(other)).thenReturn(other);
        when(content.summaries(2)).thenReturn(List.of(root(7,"Published")));

        var result=service.forCourse(principal,2);

        assertTrue(result.get(7).completed());
        assertEquals(2,result.get(7).latestScore().earnedPoints());
        assertNull(result.get(7).activeAttemptId());
        verify(attemptService).expireIfNeeded(mine);
        verify(attemptService).expireIfNeeded(other);
    }

    @Test
    void deniedEditingDoesNotLoadQuestionMetadataOrStudentHistory() {
        when(access.requireManager(principal, 2))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertThrows(ResponseStatusException.class, () -> service.forCourse(principal, 2, true));
        verifyNoInteractions(content, attempts);
    }

    @Test
    void firstSubmissionCompletesAnAssessmentEvenWithRetakesLeft() {
        Document submitted =
                new Document("_id", "attempt")
                        .append("status", "SUBMITTED")
                        .append("submitted_at", Date.from(now))
                        .append("earned_points", 1)
                        .append("total_points", 2);
        var result = service.summary(metadata("Quiz"), List.of(submitted));
        assertTrue(result.completed());
        assertEquals(2, result.attemptsRemaining());
        assertEquals(1, result.latestScore().earnedPoints());
    }

    @Test
    void anActiveFirstAttemptDoesNotMarkTheAssessmentComplete() {
        Document active = new Document("_id", "attempt").append("status", "IN_PROGRESS");
        var result = service.summary(metadata("Quiz"), List.of(active));
        assertFalse(result.completed());
        assertNull(result.latestScore());
        assertEquals("attempt", result.activeAttemptId());
    }

    @Test
    void managerReadModeDoesNotLoadStudentAttempts() {
        Users teacher = new Users();
        teacher.setUserId(11);
        teacher.setRoles(Roles.TEACHER);
        when(access.requireCurrent(principal)).thenReturn(teacher);
        when(content.summaries(2)).thenReturn(List.of(root(7, "Published")));

        var result = service.forCourse(principal, 2);

        assertEquals("Published title", result.get(7).title());
        assertEquals("Published", result.get(7).publicationStatus());
        verify(access, never()).requireManager(principal, 2);
        verifyNoInteractions(attempts);
    }

    @Test
    void studentDetailUsesPublishedMetadataAndOnlyTheirOwnedHistory() {
        Users student = new Users();
        student.setUserId(31);
        student.setRoles(Roles.STUDENT);
        when(access.requireCurrent(principal)).thenReturn(student);
        when(authoring.reference(7)).thenReturn(new AssessmentReference(7, 2, "module", "Quiz", "", false));
        when(authoring.stored(7)).thenReturn(new Document("draft", metadata("Draft title")));
        Document published = metadata("Published title").append("assessment_id", 7)
                .append("class_id", 2).append("module_id", "module").append("max_attempts", 3);
        when(authoring.published(7)).thenReturn(published);
        Document submitted = new Document("_id", "attempt").append("status", "SUBMITTED");
        when(attempts.ownedHistory(7, 31)).thenReturn(List.of(submitted));
        when(attemptService.expireIfNeeded(submitted)).thenReturn(submitted);
        when(attemptService.response(submitted, published)).thenReturn(
                new AssessmentAttemptResponse(
                        "attempt", 7, 2, "module", "Quiz", "", "SUBMITTED",
                        now, now, now, now, 1, List.of(), Map.of(), 1, 2, null, 2));

        var result = service.detail(principal, 7);

        assertEquals("Published title", result.assessment().title());
        assertEquals("Published", result.assessment().publicationStatus());
        assertEquals(1, result.attempts().size());
        verify(attempts).ownedHistory(7, 31);
        verify(attemptService).response(submitted, published);
    }

    @Test
    void managerDetailUsesPublishedSnapshotWhenAvailableAndOmitsAttemptHistory() {
        Users teacher = new Users();
        teacher.setUserId(11);
        teacher.setRoles(Roles.TEACHER);
        when(access.requireCurrent(principal)).thenReturn(teacher);
        when(authoring.reference(7)).thenReturn(new AssessmentReference(7, 2, "module", "Quiz", "", false));
        Document draft = metadata("Draft title").append("assessment_id", 7)
                .append("class_id", 2).append("module_id", "module");
        Document published = metadata("Published title").append("assessment_id", 7)
                .append("class_id", 2).append("module_id", "module");
        Document root = new Document("draft", draft).append("published", published);
        when(authoring.stored(7)).thenReturn(root);

        var result = service.detail(principal, 7);

        assertEquals("Published title", result.assessment().title());
        assertTrue(result.attempts().isEmpty());
        verifyNoInteractions(attempts, attemptService);
    }

    @Test
    void managerDetailFallsBackToDraftWhenThereIsNoPublishedSnapshot() {
        Users teacher=new Users();
        teacher.setUserId(11);
        teacher.setRoles(Roles.TEACHER);
        when(access.requireCurrent(principal)).thenReturn(teacher);
        when(authoring.reference(7)).thenReturn(
                new AssessmentReference(7,2,"module","Quiz","",false));
        when(authoring.stored(7)).thenReturn(new Document("draft",metadata("Draft title")));

        var result=service.detail(principal,7);

        assertEquals("Draft title",result.assessment().title());
        assertTrue(result.attempts().isEmpty());
        verifyNoInteractions(attempts,attemptService);
    }

    @Test
    void previewReturnsSampledPublicQuestionsWithoutAnswerKeys() {
        when(authoring.reference(7)).thenReturn(new AssessmentReference(7, 2, "module", "Quiz", "", false));
        Document option = new Document("id", "a").append("label", "A");
        Document question = new Document("id", "q1").append("prompt", "Question")
                .append("options", List.of(option)).append("correct_option_id", "a");
        Document assessment = metadata("Quiz").append("assessment_id", 7)
                .append("class_id", 2).append("module_id", "module")
                .append("bank_enabled", true).append("bank_draw_count", 1)
                .append("fixed_questions", List.of()).append("bank_questions", List.of(question));
        when(authoring.published(7)).thenReturn(assessment);

        Map<String, Object> preview = service.preview(principal, 7);

        assertEquals(true, preview.get("randomized"));
        var questions = (List<?>) preview.get("questions");
        assertEquals(1, questions.size());
        assertEquals("q1", ((com.rev.lms_backend.dto.response.AssessmentQuestion) questions.get(0)).id());
        verifyNoInteractions(attempts, attemptService);
    }

    @Test
    void summaryUsesLatestSubmittedTimeAndClampsAttemptsRemaining() {
        Document definition = metadata("Quiz").append("assessment_id", 7)
                .append("class_id", 2).append("max_attempts", 1).append("version", 5)
                .append("deleted_at", new Date());
        Document earlier = new Document("_id", "later-id")
                .append("status", "SUBMITTED")
                .append("submitted_at", Date.from(now.minusSeconds(60)))
                .append("earned_points", 4).append("total_points", 5);
        Document latest = new Document("_id", "earlier-id")
                .append("status", "SUBMITTED")
                .append("submitted_at", Date.from(now))
                .append("earned_points", 2).append("total_points", 5);

        var result = service.summary(definition, List.of(earlier, latest));

        assertTrue(result.completed());
        assertTrue(result.archived());
        assertEquals(0, result.attemptsRemaining());
        assertEquals(2, result.latestScore().earnedPoints());
        assertEquals(5, result.version());
    }
}
