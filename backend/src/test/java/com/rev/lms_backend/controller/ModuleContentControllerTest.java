package com.rev.lms_backend.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.rev.lms_backend.dto.response.AssessmentSummary;
import com.rev.lms_backend.dto.response.CourseModulesResponse;
import com.rev.lms_backend.dto.response.ModuleItemSummary;
import com.rev.lms_backend.dto.response.ModuleSummary;
import com.rev.lms_backend.dto.response.PublishedLessonResponse;
import com.rev.lms_backend.service.AssessmentReaderService;
import com.rev.lms_backend.service.CourseAccessService;
import com.rev.lms_backend.service.LessonCompletionService;
import com.rev.lms_backend.service.ModuleContentService;
import java.security.Principal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ModuleContentControllerTest {
    private final Principal principal = () -> "reader@example.com";
    private ModuleContentService service;
    private AssessmentReaderService assessments;
    private LessonCompletionService completion;
    private CourseAccessService access;
    private ModuleContentController controller;
    private final Instant now = Instant.parse("2026-12-01T10:00:00Z");

    @BeforeEach
    void setUp() {
        service = mock(ModuleContentService.class);
        assessments = mock(AssessmentReaderService.class);
        completion = mock(LessonCompletionService.class);
        access = mock(CourseAccessService.class);
        controller = new ModuleContentController(
                service, assessments, completion, access, Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void modulesFilterUnpublishedAssessmentsAndMapVisibleTitlesAndStatus() {
        ModuleItemSummary lesson = new ModuleItemSummary(
                "lesson-item", "module", "lesson", "lesson-id", null, 0, "Lesson");
        ModuleItemSummary hiddenAssessment = new ModuleItemSummary(
                "hidden", "module", "assessment", null, 10, 1, null);
        ModuleItemSummary visibleAssessment = new ModuleItemSummary(
                "visible", "module", "assessment", null, 11, 2, null);
        when(service.loadModules(principal, 2, false))
                .thenReturn(new CourseModulesResponse(
                        2, "Course", List.of(new ModuleSummary(
                                "module", "Module", 0,
                                List.of(lesson, hiddenAssessment, visibleAssessment))), true));
        when(service.loadModules(principal, 2, true))
                .thenReturn(new CourseModulesResponse(
                        2, "Course", List.of(new ModuleSummary(
                                "module", "Module", 0,
                                List.of(lesson, hiddenAssessment, visibleAssessment))), true));
        AssessmentSummary assessment = new AssessmentSummary(
                11, 2, "module", "Quiz", "", now, now, null, 3, 1, 3,
                null, null, false, false, 1, "Draft changes");
        when(assessments.forCourse(principal, 2, false)).thenReturn(Map.of(11, assessment));
        when(assessments.forCourse(principal, 2, true)).thenReturn(Map.of(11, assessment));
        when(completion.list(principal, 2)).thenReturn(List.of("lesson-id"));

        CourseModulesResponse studentView = controller.modules(principal, 2, false);
        CourseModulesResponse editingView = controller.modules(principal, 2, true);

        assertEquals(now, studentView.serverNow());
        assertEquals(2, studentView.modules().getFirst().items().size());
        assertEquals("Quiz", studentView.modules().getFirst().items().get(1).title());
        assertEquals("", studentView.modules().getFirst().items().get(1).status());
        assertEquals("Draft changes", editingView.modules().getFirst().items().get(1).status());
        verify(completion, times(2)).list(principal, 2);
    }

    @Test
    void lessonResponseIncludesOnlyViewerCompletionAndManagerPermission() {
        Map<String, Object> body = Map.of("name", "Published lesson");
        when(service.loadLesson(principal, 2, "lesson-id"))
                .thenReturn(new PublishedLessonResponse("lesson-id", "module", 2, body));
        when(completion.list(principal, 2)).thenReturn(List.of("lesson-id"));
        when(access.canManage(principal, 2)).thenReturn(true);

        PublishedLessonResponse response = controller.lesson(principal, 2, "lesson-id");

        assertEquals(body, response.content());
        assertTrue(response.completed());
        assertTrue(response.canManage());
    }
}
