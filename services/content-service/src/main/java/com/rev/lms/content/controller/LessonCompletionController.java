package com.rev.lms.content.controller;

import com.rev.lms.content.dto.request.LessonCompletionRequest;
import com.rev.lms.content.dto.response.CourseProgressResponse;
import com.rev.lms.content.dto.response.LessonProgressResponse;
import com.rev.lms.content.repository.ContentLocationRepository;
import com.rev.lms.content.service.LessonCompletionService;
import com.rev.lms.content.service.ModuleContentService;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class LessonCompletionController {
    private final LessonCompletionService service;
    private final ContentLocationRepository locations;

    public LessonCompletionController(LessonCompletionService service, ContentLocationRepository locations) {
        this.service = service;
        this.locations = locations;
    }

    /** Keep Project 2's private complete/taught toggle and exact response. */
    @PutMapping(path = "/api/v1/module3/courses/{courseId}/lessons/{lessonId}/completion",
            consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    public Map<String, Boolean> set(Authentication authentication, @PathVariable("courseId") int courseId,
                                    @PathVariable("lessonId") String lessonId, @RequestBody LessonCompletionRequest body) {
        return Map.of("completed", service.set(authentication, courseId, lessonId, body.completed()));
    }

    /** New HLD endpoint; a caller cannot choose a different user or course in the JSON body. */
    @PutMapping(path = "/api/v1/lessons/{lessonId}/progress", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('STUDENT','LEARNER')")
    public LessonProgressResponse progress(Authentication authentication, @PathVariable("lessonId") String lessonId,
                                            @RequestBody LessonCompletionRequest body) {
        ModuleContentService.requireUuid(lessonId);
        int courseId = locations.courseForLesson(lessonId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found."));
        return service.recordProgress(authentication, courseId, lessonId, body.completed());
    }

    @GetMapping("/api/v1/courses/{courseId}/content/progress")
    @PreAuthorize("hasAnyRole('STUDENT','LEARNER')")
    public CourseProgressResponse courseProgress(Authentication authentication, @PathVariable("courseId") int courseId) {
        return service.courseProgress(authentication, courseId);
    }
}
