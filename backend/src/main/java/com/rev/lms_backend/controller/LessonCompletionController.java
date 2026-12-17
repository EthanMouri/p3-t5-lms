/** Changes the authenticated viewer's lesson completion without exposing classmates' progress. */
package com.rev.lms_backend.controller;

import com.rev.lms_backend.dto.request.LessonCompletionRequest;
import com.rev.lms_backend.service.LessonCompletionService;

import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/module3/courses/{courseId}/lessons/{lessonId}/completion")
public class LessonCompletionController {
    private final LessonCompletionService service;

    public LessonCompletionController(LessonCompletionService service) {
        this.service = service;
    }

    /** The service obtains the user from the session; there is no userId parameter. */
    @PutMapping
    public Map<String, Boolean> set(
            Principal principal,
            @PathVariable("courseId") int course,
            @PathVariable("lessonId") String lesson,
            @RequestBody LessonCompletionRequest input) {
        return Map.of("completed", service.set(principal, course, lesson, input.completed()));
    }
}
