/** Combines authorized SQL module references with published Mongo lesson content. */
package com.rev.lms_backend.service;
import com.rev.lms_backend.repository.LessonMongoRepository;
import com.rev.lms_backend.repository.ModuleSqlRepository;

import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.dto.response.CourseModulesResponse;
import com.rev.lms_backend.dto.response.ModuleItemSummary;
import com.rev.lms_backend.dto.response.ModuleSummary;
import com.rev.lms_backend.dto.response.PublishedLessonResponse;
import com.rev.lms_backend.dto.response.LessonListingSummary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Read-only checkpoint: no course, lesson, draft, or completion is changed here. */
@Service
public class ModuleContentService {
    private final CourseAccessService access;
    private final ModuleSqlRepository modules;
    private final LessonMongoRepository lessons;

    /** Separates permission checks, SQL membership, and Mongo content reads. */
    public ModuleContentService(CourseAccessService access, ModuleSqlRepository modules,
                                LessonMongoRepository lessons) {
        this.access = access;
        this.modules = modules;
        this.lessons = lessons;
    }

    /** Lists published lessons and existing assessment references in saved module order. */
    public CourseModulesResponse loadModules(Principal principal, int courseId) {
        return loadModules(principal, courseId, false);
    }

    /** Editor mode lists draft titles only after server-side management authorization. */
    public CourseModulesResponse loadModules(Principal principal, int courseId, boolean editing) {
        if (editing) access.requireManager(principal, courseId);
        ClassModel course = access.requireReader(principal, courseId);
        List<ModuleSummary> headers = modules.findModules(courseId);
        List<ModuleItemSummary> items = modules.findItems(courseId);
        List<String> lessonIds = items.stream().filter(item -> "lesson".equals(item.kind()))
            .map(ModuleItemSummary::lessonId).toList();
        Map<String, LessonListingSummary> draftSummaries = editing
            ? lessons.findEditorSummaries(courseId, lessonIds) : Map.of();
        Map<String, String> titles = editing ? Map.of() : lessons.findPublishedTitles(courseId, lessonIds);
        Map<String, java.time.Instant> creationDates = lessons.findCreationDates(courseId, lessonIds);
        Map<String, List<ModuleItemSummary>> grouped = new LinkedHashMap<>();
        for (ModuleSummary header : headers) grouped.put(header.id(), new ArrayList<>());
        for (ModuleItemSummary item : items) {
            List<ModuleItemSummary> group = grouped.get(item.moduleId());
            if (group == null) continue;
            String title = item.title();
            String status = "";
            if ("lesson".equals(item.kind())) {
                if (editing) {
                    LessonListingSummary summary = draftSummaries.get(item.lessonId());
                    title = summary == null ? null : summary.title();
                    status = summary == null ? "" : summary.status();
                } else {
                    title = titles.get(item.lessonId());
                }
            }
            // Unpublished/missing lessons and invalid external references do not appear as readable links.
            if (title == null || title.isBlank()) continue;
            group.add(new ModuleItemSummary(item.id(), item.moduleId(), item.kind(), item.lessonId(),
                item.assessmentId(), item.position(), title, status,
                "lesson".equals(item.kind()) ? creationDates.get(item.lessonId()) : null));
        }
        List<ModuleSummary> result = headers.stream().map(header -> new ModuleSummary(
            header.id(), header.name(), header.position(), List.copyOf(grouped.get(header.id())))).toList();
        return new CourseModulesResponse(courseId, course.getClassName(), result, access.canManage(principal, courseId));
    }

    /** Reads a lesson only after both course access and SQL membership have been established. */
    public PublishedLessonResponse loadLesson(Principal principal, int courseId, String lessonId) {
        access.requireReader(principal, courseId);
        requireUuid(lessonId);
        String moduleId = modules.findLessonModule(courseId, lessonId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found in this course."));
        Map<String, Object> content = lessons.findPublished(courseId, lessonId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Published lesson not found."));
        return new PublishedLessonResponse(lessonId, moduleId, courseId, content);
    }

    /** Accepts a canonical UUID instead of a name or a fragment used as an ID. */
    private void requireUuid(String lessonId) {
        try {
            if (lessonId == null || !UUID.fromString(lessonId).toString().equalsIgnoreCase(lessonId)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lesson ID must be a UUID.");
        }
    }
}

