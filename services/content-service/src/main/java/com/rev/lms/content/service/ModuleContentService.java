package com.rev.lms.content.service;

import com.rev.lms.content.client.AssessmentServiceClient;
import com.rev.lms.content.dto.response.AssessmentSummary;
import com.rev.lms.content.dto.response.CourseModulesResponse;
import com.rev.lms.content.dto.response.LessonListingSummary;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;
import com.rev.lms.content.dto.response.PublishedLessonResponse;
import com.rev.lms.content.repository.LessonCompletionRepository;
import com.rev.lms.content.repository.LessonMongoRepository;
import com.rev.lms.content.repository.ModuleMongoRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Reads content from MongoDB and composes the original frontend's course response. */
@Service
public class ModuleContentService {
    private final CourseAccessService access;
    private final ModuleMongoRepository modules;
    private final LessonMongoRepository lessons;
    private final LessonCompletionRepository completion;
    private final AssessmentServiceClient assessments;

    public ModuleContentService(CourseAccessService access, ModuleMongoRepository modules,
                                LessonMongoRepository lessons, LessonCompletionRepository completion,
                                AssessmentServiceClient assessments) {
        this.access = access;
        this.modules = modules;
        this.lessons = lessons;
        this.completion = completion;
        this.assessments = assessments;
    }

    public CourseModulesResponse loadModules(Authentication authentication, int courseId, boolean editing) {
        var viewer = access.requireReader(authentication, courseId);
        if (editing && !viewer.canManage()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot edit this course.");
        }

        List<ModuleSummary> headers = modules.findModules(courseId).stream()
                .sorted(Comparator.comparingInt(ModuleSummary::position).thenComparing(ModuleSummary::id))
                .toList();
        List<ModuleItemSummary> items = modules.findItems(courseId);
        List<String> lessonIds = items.stream().filter(item -> isLesson(item) && item.lessonId() != null)
                .map(ModuleItemSummary::lessonId).distinct().toList();

        Map<String, LessonListingSummary> editorSummaries = editing
                ? lessons.findEditorSummaries(courseId, lessonIds) : Map.of();
        Map<String, String> publishedTitles = editing
                ? Map.of() : lessons.findPublishedTitles(courseId, lessonIds);
        Map<String, Instant> creationDates = lessons.findCreationDates(courseId, lessonIds);

        // Do not contact another service unnecessarily for a lesson-only course.
        Map<Integer, AssessmentSummary> remote = Map.of();
        boolean assessmentsAvailable = true;
        if (items.stream().anyMatch(ModuleContentService::isAssessment)) {
            try {
                remote = assessments.forCourse(courseId, editing, ((JwtAuthenticationToken) authentication).getToken().getTokenValue());
            } catch (ResponseStatusException error) {
                // Missing or unavailable assessment endpoints must not hide lessons.
                // Authorization failures still propagate; no draft assessment information is fabricated.
                if (error.getStatusCode() != HttpStatus.NOT_FOUND && error.getStatusCode() != HttpStatus.SERVICE_UNAVAILABLE) throw error;
                assessmentsAvailable = false;
            }
        }

        Map<String, List<ModuleItemSummary>> byModule = new LinkedHashMap<>();
        for (ModuleSummary header : headers) byModule.put(header.id(), new ArrayList<>());
        Map<Integer, AssessmentSummary> visibleAssessments = new LinkedHashMap<>();
        for (ModuleItemSummary item : items) {
            List<ModuleItemSummary> group = byModule.get(item.moduleId());
            if (group == null) continue;

            String title;
            String status = "";
            Instant createdAt = null;
            if (isLesson(item) && item.lessonId() != null) {
                if (editing) {
                    LessonListingSummary summary = editorSummaries.get(item.lessonId());
                    if (summary == null) continue;
                    title = summary.title();
                    status = summary.status();
                } else {
                    title = publishedTitles.get(item.lessonId());
                }
                createdAt = creationDates.get(item.lessonId());
            } else if (isAssessment(item) && item.assessmentId() != null) {
                AssessmentSummary summary = remote.get(item.assessmentId());
                if (summary == null || summary.courseId() != courseId
                        || !item.moduleId().equals(summary.moduleId()) || summary.archived()
                        || (!editing && !"Published".equals(summary.publicationStatus()))) {
                    continue;
                }
                title = summary.title();
                status = editing ? summary.publicationStatus() : "";
                if (title == null || title.isBlank()) continue;
                visibleAssessments.put(summary.id(), summary);
            } else {
                continue;
            }
            if (title == null || title.isBlank()) continue;
            // Project 2 frontend expects lowercase "lesson"/"assessment", not Mongo enum values.
            group.add(new ModuleItemSummary(item.id(), item.moduleId(), isLesson(item) ? "lesson" : "assessment",
                    item.lessonId(), item.assessmentId(), item.position(), title, status, createdAt));
        }
        List<ModuleSummary> result = headers.stream().map(header ->
                new ModuleSummary(header.id(), header.name(), header.position(),
                        byModule.get(header.id()).stream()
                                .sorted(Comparator.comparingInt(ModuleItemSummary::position).thenComparing(ModuleItemSummary::id))
                                .toList())).toList();

        Set<String> visibleLessonIds = result.stream().flatMap(module -> module.items().stream())
                .filter(ModuleContentService::isLesson).map(ModuleItemSummary::lessonId).collect(Collectors.toSet());
        List<String> completedIds = completion.completed(courseId, viewer.userId()).stream()
                .filter(visibleLessonIds::contains).toList();

        return new CourseModulesResponse(courseId, viewer.course().className(), result, viewer.canManage(),
                completedIds, visibleAssessments, Instant.now(), assessmentsAvailable);
    }

    public PublishedLessonResponse loadLesson(Authentication authentication, int courseId, String lessonId) {
        var viewer = access.requireReader(authentication, courseId);
        requireUuid(lessonId);
        String moduleId = modules.findLessonModule(courseId, lessonId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found in this course."));
        Map<String, Object> content = lessons.findPublished(courseId, lessonId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Published lesson not found."));
        return new PublishedLessonResponse(lessonId, moduleId, courseId, content,
                completion.isCompleted(courseId, lessonId, viewer.userId()), viewer.canManage());
    }

    private static boolean isLesson(ModuleItemSummary item) {
        return "lesson".equalsIgnoreCase(item.kind());
    }

    private static boolean isAssessment(ModuleItemSummary item) {
        return "assessment".equalsIgnoreCase(item.kind());
    }

    public static void requireUuid(String value) {
        try {
            if (value == null || !UUID.fromString(value).toString().equalsIgnoreCase(value)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid content UUID is required.");
        }
    }
}
