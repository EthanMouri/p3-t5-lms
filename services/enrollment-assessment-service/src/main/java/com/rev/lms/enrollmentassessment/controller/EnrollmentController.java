package com.rev.lms.enrollmentassessment.controller;
import com.rev.lms.enrollmentassessment.service.EnrollmentService;
import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
public class EnrollmentController {
    private final EnrollmentService service;
    public EnrollmentController(EnrollmentService service){this.service=service;}
    @PostMapping({"/api/v1/enrollments/{course}","/api/v1/courses/{course}/enrollments"})
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String,Object> request(Principal p,@PathVariable int course){return service.request(p,course);}
    @GetMapping({"/api/v1/enrollments/{id}"})
    public Map<String,Object> status(Principal p,@PathVariable String id){return service.byId(p,id);}
    @GetMapping("/api/v1/courses/{course}/enrollments/me")
    public Map<String,Object> mine(Principal p,@PathVariable int course){return service.mine(p,course);}
    @GetMapping("/api/v1/courses/{course}/roster-ids")
    public List<Integer> rosterIds(Principal p,@PathVariable int course){return service.rosterIds(p,course);}
    @GetMapping("/api/classes/enrolled")
    public List<Map<String,Object>> enrolled(Principal p){return service.enrolled(p);}
}
