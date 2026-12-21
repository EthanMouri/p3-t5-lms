package com.rev.lms.enrollmentassessment.service;

import com.rev.lms.enrollmentassessment.dto.response.*;
import com.rev.lms.enrollmentassessment.dto.request.*;
import java.security.Principal;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Local sample questions only. No model, network AI calls, or paid credentials. */
@Service
public class AssessmentAiService {
    private final AssessmentAuthoringService authoring;
    private final CourseAccessService access;
    private final AuthenticatedServiceClient content;
    public AssessmentAiService(AssessmentAuthoringService authoring,CourseAccessService access,
        @Value("${lms.enrollment.content-url:http://127.0.0.1:8083}") String url){
        this.authoring=authoring;this.access=access;content=new AuthenticatedServiceClient(url,"Content Service");
    }
    public AssessmentEditorResponse draft(Principal p,int id,String lesson,int count){
        if(count<1||count>10)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose 1–10 questions.");
        try { UUID.fromString(lesson); } catch(RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a valid lesson.");
        }
        var ref=authoring.reference(id);
        var actor=access.requireEditor(p,ref.courseId());
        var current=authoring.editor(p,id);
        var lessonData=content.get("/api/v1/courses/{course}/content/lessons/{lesson}",actor.token(),ref.courseId(),lesson);
        if(content.positiveInteger(lessonData,"courseId")!=ref.courseId())throw CourseAccessService.forbidden();
        if(lessonData.get("content")==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Lesson has no content.");
        List<AssessmentQuestionInput> generated=new ArrayList<>();
        for(int i=0;i<count;i++) {
            var choices=List.of("Apply the lesson's stated concepts","Ignore the lesson","Skip every example","Assume no practice is needed")
                    .stream().map(o->new AssessmentOptionInput(UUID.randomUUID().toString(),o)).toList();
            generated.add(new AssessmentQuestionInput("ai-"+UUID.randomUUID(),"Sample draft "+(i+1)+": Which response best reflects the lesson?",choices,choices.getFirst().id()));
        }
        var existing=new ArrayList<>(current.fixedQuestions().stream().map(AssessmentAiService::input).toList());
        existing.addAll(generated);
        var a=current.assessment();
        var saved=authoring.update(p,id,new AssessmentSaveRequest(a.title(),a.description(),a.startAt(),a.dueAt(),a.timeLimitMinutes(),a.maxAttempts(),existing,current.bankEnabled(),current.bankDrawCount(),current.bankQuestions().stream().map(AssessmentAiService::input).toList(),false,a.version()));
        return authoring.editor(p,saved.id());
    }
    private static AssessmentQuestionInput input(AssessmentBankQuestion q){
        return new AssessmentQuestionInput(q.id(),q.prompt(),q.options().stream().map(o->new AssessmentOptionInput(o.id(),o.label())).toList(),q.correctOptionId());
    }
}
