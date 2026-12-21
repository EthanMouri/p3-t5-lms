package com.rev.lms.enrollmentassessment.controller;
import com.rev.lms.enrollmentassessment.service.AssessmentModuleGuard;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/assessments/courses/{course}/modules/{module}/deletion")
public class AssessmentModuleGuardController {
    private final AssessmentModuleGuard guard;
    public AssessmentModuleGuardController(AssessmentModuleGuard guard){this.guard=guard;}
    @PutMapping @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reserve(Principal p,@PathVariable int course,@PathVariable String module){guard.reserve(p,course,module);}
    @DeleteMapping @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(Principal p,@PathVariable int course,@PathVariable String module){guard.release(p,course,module);}
}
