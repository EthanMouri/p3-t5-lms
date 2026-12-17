/** Exposes authenticated assessment metadata, owned attempts, saved answers, and submission. */
package com.rev.lms_backend.controller;

import com.rev.lms_backend.dto.request.*;
import com.rev.lms_backend.dto.response.*;
import com.rev.lms_backend.service.*;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.*;

@RestController
public class AssessmentController {
    private final AssessmentCatalogService catalog;
    private final AssessmentReaderService reader;
    private final AssessmentAttemptService attempts;

    public AssessmentController(
            AssessmentCatalogService catalog,
            AssessmentReaderService reader,
            AssessmentAttemptService attempts) {
        this.catalog = catalog;
        this.reader = reader;
        this.attempts = attempts;
    }

    @GetMapping("/api/courses")
    public List<com.rev.lms_backend.dto.CourseResponse> courses() {
        return catalog.courses();
    }

    @PostMapping("/api/v1/enrollments/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enroll(Principal principal, @PathVariable("courseId") int course) {
        catalog.enroll(principal, course);
    }

    @GetMapping("/api/v1/assessments/{id}")
    public AssessmentDetailResponse detail(Principal principal, @PathVariable("id") int id) {
        return reader.detail(principal, id);
    }

    @GetMapping("/api/v1/assessments/{id}/preview")
    public Map<String, Object> preview(Principal principal, @PathVariable("id") int id) {
        return reader.preview(principal, id);
    }

    @PostMapping("/api/v1/assessments/{id}/attempts")
    public AssessmentAttemptResponse start(
            Principal principal,
            @PathVariable("id") int id,
            @RequestBody AssessmentStartRequest input) {
        return attempts.start(principal, id, input.requestId());
    }

    @GetMapping("/api/v1/assessments/{id}/attempts/{attemptId}")
    public AssessmentAttemptResponse attempt(
            Principal principal,
            @PathVariable("id") int id,
            @PathVariable("attemptId") String attempt) {
        return attempts.load(principal, id, attempt);
    }

    @PutMapping("/api/v1/assessments/{id}/attempts/{attemptId}/answers")
    public AssessmentAttemptResponse answers(
            Principal principal,
            @PathVariable("id") int id,
            @PathVariable("attemptId") String attempt,
            @RequestBody AssessmentAnswersRequest input) {
        return attempts.save(principal, id, attempt, input);
    }

    @PostMapping("/api/v1/assessments/{id}/attempts/{attemptId}/submit")
    public AssessmentAttemptResponse submit(
            Principal principal,
            @PathVariable("id") int id,
            @PathVariable("attemptId") String attempt,
            @RequestBody AssessmentAnswersRequest input) {
        return attempts.submit(principal, id, attempt, input);
    }
}
