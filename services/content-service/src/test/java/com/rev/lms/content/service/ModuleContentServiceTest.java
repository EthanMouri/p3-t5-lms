package com.rev.lms.content.service;

import com.rev.lms.content.client.AssessmentServiceClient;
import com.rev.lms.content.client.CourseServiceClient.CourseDetails;
import com.rev.lms.content.dto.response.AssessmentSummary;
import com.rev.lms.content.dto.response.LessonListingSummary;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;
import com.rev.lms.content.repository.LessonCompletionRepository;
import com.rev.lms.content.repository.LessonMongoRepository;
import com.rev.lms.content.repository.ModuleMongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ModuleContentServiceTest {
    private static final int COURSE = 25;
    private static final int VIEWER = 12;
    private static final String MODULE = UUID.randomUUID().toString();
    private static final String LESSON = UUID.randomUUID().toString();
    private static final String DRAFT = UUID.randomUUID().toString();
    private static final int ASSESSMENT = 99;
    private static final Instant CREATED = Instant.parse("2026-01-01T12:00:00Z");
    private final Authentication authentication = new JwtAuthenticationToken(
            Jwt.withTokenValue("token").header("alg", "RS256").subject("12")
                    .claim("status", "ACTIVE").build(),
            List.of(new SimpleGrantedAuthority("ROLE_STUDENT")));
    private CourseAccessService access;
    private ModuleMongoRepository modules;
    private LessonMongoRepository lessons;
    private LessonCompletionRepository completion;
    private AssessmentServiceClient assessments;
    private ModuleContentService service;

    @BeforeEach
    void setup() {
        access = mock(CourseAccessService.class);
        modules = mock(ModuleMongoRepository.class);
        lessons = mock(LessonMongoRepository.class);
        completion = mock(LessonCompletionRepository.class);
        assessments = mock(AssessmentServiceClient.class);
        service = new ModuleContentService(access, modules, lessons, completion, assessments);
        grant(false);
        when(modules.findModules(COURSE)).thenReturn(List.of(new ModuleSummary(MODULE, "Module One", 0, List.of())));
        when(modules.findItems(COURSE)).thenReturn(List.of(
                lessonItem("row-draft", DRAFT, 2),
                new ModuleItemSummary("row-assessment", MODULE, "ASSESSMENT", null, ASSESSMENT, 1, "", "", null),
                lessonItem("row-lesson", LESSON, 0)));
        when(lessons.findPublishedTitles(eq(COURSE), anyList())).thenReturn(Map.of(LESSON, "Published lesson"));
        when(lessons.findEditorSummaries(eq(COURSE), anyList())).thenReturn(Map.of(
                LESSON, new LessonListingSummary("Updated lesson", "Draft changes"),
                DRAFT, new LessonListingSummary("Unpublished lesson", "Draft")));
        when(lessons.findCreationDates(eq(COURSE), anyList())).thenReturn(Map.of(LESSON, CREATED));
        when(completion.completed(COURSE, VIEWER)).thenReturn(List.of(LESSON, DRAFT));
        when(assessments.forCourse(COURSE, false, "token")).thenReturn(Map.of(ASSESSMENT, assessment(MODULE, "Published")));
        when(assessments.forCourse(COURSE, true, "token")).thenReturn(Map.of(ASSESSMENT, assessment(MODULE, "Draft changes")));
    }

    @Test
    void originalViewerResponseContainsOnlyPublishedContentInSavedOrder() {
        var result = service.loadModules(authentication, COURSE, false);
        assertEquals(COURSE, result.courseId());
        assertEquals("Example Course", result.courseTitle());
        assertFalse(result.canManage());
        var items = result.modules().getFirst().items();
        assertEquals(List.of("row-lesson", "row-assessment"), items.stream().map(ModuleItemSummary::id).toList());
        assertEquals("lesson", items.getFirst().kind());
        assertEquals("assessment", items.getLast().kind());
        assertEquals("Published lesson", items.getFirst().title());
        assertEquals(CREATED, items.getFirst().createdAt());
        assertEquals("Assessment title", items.getLast().title());
        assertEquals(List.of(LESSON), result.completedLessonIds());
        assertEquals(java.util.Set.of(ASSESSMENT), result.assessments().keySet());
        assertNotNull(result.serverNow());
        verify(lessons, never()).findEditorSummaries(anyInt(), anyList());
    }

    @Test
    void managerEditorIncludesDraftTitlesAndPublicationStatus() {
        grant(true);
        var result = service.loadModules(authentication, COURSE, true);
        assertTrue(result.canManage());
        var rows = result.modules().getFirst().items();
        assertEquals(List.of("Updated lesson", "Assessment title", "Unpublished lesson"),
                rows.stream().map(ModuleItemSummary::title).toList());
        assertEquals(List.of("Draft changes", "Draft changes", "Draft"),
                rows.stream().map(ModuleItemSummary::status).toList());
        verify(lessons, never()).findPublishedTitles(anyInt(), anyList());
    }

    @Test
    void studentCannotRequestEditorData() {
        status(HttpStatus.FORBIDDEN, () -> service.loadModules(authentication, COURSE, true));
        verifyNoInteractions(modules, lessons, completion, assessments);
    }

    @Test
    void deniedCourseReadDoesNotQueryContent() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(access).requireReader(authentication, COURSE);
        status(HttpStatus.FORBIDDEN, () -> service.loadModules(authentication, COURSE, false));
        verifyNoInteractions(modules, lessons, completion, assessments);
    }

    @Test
    void assessmentWithWrongModuleOrDraftPublicationIsHidden() {
        when(assessments.forCourse(COURSE, false, "token")).thenReturn(Map.of(ASSESSMENT, assessment("wrong-module", "Published")));
        var wrongModule = service.loadModules(authentication, COURSE, false);
        assertTrue(wrongModule.assessments().isEmpty());
        assertEquals(1, wrongModule.modules().getFirst().items().size());
        when(assessments.forCourse(COURSE, false, "token")).thenReturn(Map.of(ASSESSMENT, assessment(MODULE, "Draft")));
        var draft = service.loadModules(authentication, COURSE, false);
        assertTrue(draft.assessments().isEmpty());
        assertEquals(1, draft.modules().getFirst().items().size());
    }

    @Test
    void lessonOnlyCourseDoesNotCallAssessmentService() {
        when(modules.findItems(COURSE)).thenReturn(List.of(lessonItem("row-lesson", LESSON, 0)));
        var result = service.loadModules(authentication, COURSE, false);
        assertTrue(result.assessments().isEmpty());
        verifyNoInteractions(assessments);
    }

    @Test
    void assessmentFailureIsNotMisrepresentedAsNoAssessments() {
        when(assessments.forCourse(COURSE, false, "token"))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
        var result = service.loadModules(authentication, COURSE, false);
        assertFalse(result.assessmentsAvailable());
        assertEquals(1,result.modules().getFirst().items().size());
        assertTrue(result.assessments().isEmpty());
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND))
                .when(assessments).forCourse(COURSE, false, "token");
        assertFalse(service.loadModules(authentication, COURSE, false).assessmentsAvailable());
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
                .when(assessments).forCourse(COURSE, false, "token");
        status(HttpStatus.FORBIDDEN, () -> service.loadModules(authentication, COURSE, false));
    }

    @Test
    void publishedLessonReturnsOnlyPublishedContentAndOwnCompletion() {
        when(modules.findLessonModule(COURSE, LESSON)).thenReturn(Optional.of(MODULE));
        when(lessons.findPublished(COURSE, LESSON)).thenReturn(Optional.of(Map.of("name", "Published")));
        when(completion.isCompleted(COURSE, LESSON, VIEWER)).thenReturn(true);
        var result = service.loadLesson(authentication, COURSE, LESSON);
        assertEquals(LESSON, result.id());
        assertEquals(MODULE, result.moduleId());
        assertEquals(Map.of("name", "Published"), result.content());
        assertTrue(result.completed());
        assertFalse(result.canManage());
        verify(lessons, never()).findEditable(anyInt(), anyString());
    }

    @Test
    void unknownAndUnpublishedLessonsDoNotReturnContent() {
        when(modules.findLessonModule(COURSE, LESSON)).thenReturn(Optional.empty());
        status(HttpStatus.NOT_FOUND, () -> service.loadLesson(authentication, COURSE, LESSON));
        verifyNoInteractions(lessons, completion);
        when(modules.findLessonModule(COURSE, LESSON)).thenReturn(Optional.of(MODULE));
        when(lessons.findPublished(COURSE, LESSON)).thenReturn(Optional.empty());
        status(HttpStatus.NOT_FOUND, () -> service.loadLesson(authentication, COURSE, LESSON));
        verifyNoInteractions(completion);
    }

    @Test
    void malformedLessonIdDoesNotQueryMongo() {
        status(HttpStatus.BAD_REQUEST, () -> service.loadLesson(authentication, COURSE, "bad-id"));
        verifyNoInteractions(modules, lessons, completion);
    }

    private void grant(boolean manager) {
        when(access.requireReader(authentication, COURSE)).thenReturn(new CourseAccessService.ReaderAccess(
                new CourseDetails(COURSE, "Example Course", 8, "PUBLISHED"), VIEWER, manager));
    }

    private static ModuleItemSummary lessonItem(String row, String lessonId, int position) {
        return new ModuleItemSummary(row, MODULE, "LESSON", lessonId, null, position, "", "", null);
    }

    private static AssessmentSummary assessment(String moduleId, String status) {
        return new AssessmentSummary(ASSESSMENT, COURSE, moduleId, "Assessment title", "Description",
                CREATED, CREATED.plusSeconds(3600), 20, 2, 5, 2, null, null, false, false, 1, status);
    }

    private static void status(HttpStatus expected, Runnable operation) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, operation::run).getStatusCode());
    }
}
