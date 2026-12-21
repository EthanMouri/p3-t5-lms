/** Exposes authenticated assessment metadata, owned attempts, saved answers, and submission. */
package com.rev.lms.enrollmentassessment.controller;

import com.rev.lms.enrollmentassessment.dto.request.*;
import com.rev.lms.enrollmentassessment.dto.response.*;
import com.rev.lms.enrollmentassessment.service.*;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.*;

@RestController
public class AssessmentController {
    private final AssessmentReaderService reader;
    private final AssessmentAttemptService attempts;
    private final AssessmentAuthoringService authoring;

    public AssessmentController(
            AssessmentReaderService reader,
            AssessmentAttemptService attempts, AssessmentAuthoringService authoring) {
        this.reader = reader;
        this.attempts = attempts;
        this.authoring = authoring;
    }

    @GetMapping("/api/v1/courses/{course}/assessments")
    public Map<Integer, AssessmentSummary> list(Principal principal,@PathVariable int course,@RequestParam(defaultValue="false") boolean editing) { return reader.forCourse(principal,course,editing); }

    public record CourseAssessmentRequest(String moduleId, AssessmentSaveRequest assessment) {}
    @PostMapping("/api/v1/courses/{course}/assessments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssessmentSummary create(Principal p,@PathVariable int course,@RequestBody CourseAssessmentRequest body){
        if(body.moduleId()==null || body.assessment()==null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,"Module and assessment required.");
        return authoring.create(p,course,body.moduleId(),body.assessment());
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
