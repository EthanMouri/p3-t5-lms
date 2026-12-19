package com.rev.lms.content.controller;

import com.rev.lms.content.dto.response.CourseModulesResponse;
import com.rev.lms.content.dto.response.PublishedLessonResponse;
import com.rev.lms.content.service.ModuleContentService;
import com.rev.lms.content.repository.ContentLocationRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@PreAuthorize("isAuthenticated()")
public class ModuleContentController {
    private final ModuleContentService content;
    private final ContentLocationRepository locations;

    public ModuleContentController(ModuleContentService content, ContentLocationRepository locations) {
        this.content = content;
        this.locations = locations;
    }

    @GetMapping({"/api/v1/module3/courses/{courseId}/modules",
            "/api/v1/courses/{courseId}/content", "/api/v1/courses/{courseId}/modules"})
    public CourseModulesResponse modules(Authentication authentication,
                                         @PathVariable("courseId") int courseId,
                                         @RequestParam(name = "editing", defaultValue = "false") boolean editing) {
        return content.loadModules(authentication, courseId, editing);
    }

    @GetMapping({"/api/v1/module3/courses/{courseId}/lessons/{lessonId}",
            "/api/v1/courses/{courseId}/content/lessons/{lessonId}"})
    public PublishedLessonResponse lesson(Authentication authentication,
                                          @PathVariable("courseId") int courseId,
                                          @PathVariable("lessonId") String lessonId) {
        return content.loadLesson(authentication, courseId, lessonId);
    }

    @GetMapping("/api/v1/lessons/{lessonId}")
    public PublishedLessonResponse lessonById(Authentication authentication,
                                              @PathVariable("lessonId") String lessonId) {
        ModuleContentService.requireUuid(lessonId);
        int courseId = locations.courseForLesson(lessonId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found."));
        return lesson(authentication, courseId, lessonId);
    }
}
