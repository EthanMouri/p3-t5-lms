/** Uses service ownership/admin checks for assessment authoring, roster reads, and feedback. */
package com.rev.lms.enrollmentassessment.controller;

import com.rev.lms.enrollmentassessment.dto.request.*;
import com.rev.lms.enrollmentassessment.dto.response.*;
import com.rev.lms.enrollmentassessment.service.*;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/assessments")
public class AssessmentManagementController {
    private final AssessmentAuthoringService authoring;
    private final AssessmentRosterService rosters;
    private final AssessmentAiService ai;

    public AssessmentManagementController(
            AssessmentAuthoringService authoring, AssessmentRosterService rosters, AssessmentAiService ai) {
        this.authoring = authoring;
        this.rosters = rosters;
        this.ai = ai;
    }

    public record AiRequest(String lessonId,int count){}
    @PostMapping("/{id}/questions/ai-draft")
    public AssessmentEditorResponse draft(Principal p,@PathVariable int id,@RequestBody AiRequest request){
        return ai.draft(p,id,request.lessonId(),request.count());
    }
    @GetMapping("/courses/{courseId}/modules/{moduleId}/editor")
    public AssessmentEditorResponse newEditor(
            Principal principal,
            @PathVariable("courseId") int course,
            @PathVariable("moduleId") String module) {
        return authoring.newEditor(principal, course, module);
    }

    @PostMapping("/courses/{courseId}/modules/{moduleId}")
    @ResponseStatus(HttpStatus.CREATED)
    public AssessmentSummary create(
            Principal principal,
            @PathVariable("courseId") int course,
            @PathVariable("moduleId") String module,
            @RequestBody AssessmentSaveRequest input) {
        return authoring.create(principal, course, module, input);
    }

    @GetMapping("/{id}/editor")
    public AssessmentEditorResponse editor(Principal principal, @PathVariable("id") int id) {
        return authoring.editor(principal, id);
    }

    @PutMapping("/{id}")
    public AssessmentSummary update(
            Principal principal,
            @PathVariable("id") int id,
            @RequestBody AssessmentSaveRequest input) {
        return authoring.update(principal, id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal principal, @PathVariable("id") int id) {
        authoring.delete(principal, id);
    }

    @PutMapping("/{id}/location")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void move(
            Principal principal,
            @PathVariable("id") int id,
            @RequestBody AssessmentMoveRequest input) {
        authoring.move(principal, id, input);
    }

    @PostMapping("/{id}/reference-retry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retryReference(Principal p,@PathVariable int id){authoring.retryReference(p,id);}

    @GetMapping("/{id}/students")
    public AssessmentRosterResponse students(Principal principal, @PathVariable("id") int id) {
        return rosters.roster(principal, id);
    }

    @PutMapping("/{id}/feedback")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void feedback(
            Principal principal,
            @PathVariable("id") int id,
            @RequestBody AssessmentFeedbackRequest input) {
        rosters.feedback(principal, id, input);
    }
}
