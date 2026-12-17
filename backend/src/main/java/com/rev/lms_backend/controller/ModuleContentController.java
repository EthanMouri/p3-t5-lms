/** Exposes the first database-backed module and published-lesson read endpoints. */
package com.rev.lms_backend.controller;

import com.rev.lms_backend.dto.response.CourseModulesResponse;
import com.rev.lms_backend.dto.response.PublishedLessonResponse;
import com.rev.lms_backend.service.ModuleContentService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

/** Uses the existing JWT security chain; role names in frontend URLs are not permissions. */
@RestController
@RequestMapping("/api/v1/module3/courses/{courseId}")
public class ModuleContentController {
    private final ModuleContentService service;
    private final com.rev.lms_backend.service.AssessmentReaderService assessments;
    private final com.rev.lms_backend.service.LessonCompletionService completion;
    private final com.rev.lms_backend.service.CourseAccessService access;
    private final java.time.Clock clock;

    /** Receives the service from Spring's dependency injection. */
    public ModuleContentController(
            ModuleContentService service,
            com.rev.lms_backend.service.AssessmentReaderService assessments,
            com.rev.lms_backend.service.LessonCompletionService completion,
            com.rev.lms_backend.service.CourseAccessService access,
            java.time.Clock clock) {
        this.service = service;
        this.assessments = assessments;
        this.completion = completion;
        this.access = access;
        this.clock = clock;
    }

    /** Returns module headers and their published content links for an authorized reader. */
    @GetMapping("/modules")
    public CourseModulesResponse modules(
            Principal principal,
            @PathVariable("courseId") int courseId,
            @RequestParam(name = "editing", defaultValue = "false") boolean editing) {
        var result = service.loadModules(principal, courseId, editing);
        var metadata = assessments.forCourse(principal, courseId, editing);
        // Draft-only assessments are absent for students; published titles do not leak draft edits.
        var visible =
                result.modules().stream()
                        .map(
                                module ->
                                        new com.rev.lms_backend.dto.response.ModuleSummary(
                                                module.id(),
                                                module.name(),
                                                module.position(),
                                                module.items().stream()
                                                        .filter(
                                                                item ->
                                                                        !"assessment"
                                                                                        .equals(
                                                                                                item
                                                                                                        .kind())
                                                                                || metadata
                                                                                        .containsKey(
                                                                                                item
                                                                                                        .assessmentId()))
                                                        .map(
                                                                item -> {
                                                                    if (!"assessment"
                                                                            .equals(item.kind()))
                                                                        return item;
                                                                    var a =
                                                                            metadata.get(
                                                                                    item
                                                                                            .assessmentId());
                                                                    return new com.rev.lms_backend
                                                                            .dto.response
                                                                            .ModuleItemSummary(
                                                                            item.id(),
                                                                            item.moduleId(),
                                                                            item.kind(),
                                                                            item.lessonId(),
                                                                            item.assessmentId(),
                                                                            item.position(),
                                                                            a.title(),
                                                                            editing
                                                                                    ? a
                                                                                            .publicationStatus()
                                                                                    : "",
                                                                            item.createdAt());
                                                                })
                                                        .toList()))
                        .toList();
        return new CourseModulesResponse(
                result.courseId(),
                result.courseTitle(),
                visible,
                result.canManage(),
                completion.list(principal, courseId),
                metadata,
                clock.instant());
    }

    /** Returns one published lesson snapshot without its editable draft or database metadata. */
    @GetMapping("/lessons/{lessonId}")
    public PublishedLessonResponse lesson(
            Principal principal,
            @PathVariable("courseId") int courseId,
            @PathVariable("lessonId") String lessonId) {
        var result = service.loadLesson(principal, courseId, lessonId);
        return new PublishedLessonResponse(
                result.id(),
                result.moduleId(),
                result.courseId(),
                result.content(),
                completion.list(principal, courseId).contains(lessonId),
                access.canManage(principal, courseId));
    }
}
