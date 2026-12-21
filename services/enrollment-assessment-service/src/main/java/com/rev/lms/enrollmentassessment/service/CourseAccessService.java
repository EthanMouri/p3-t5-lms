package com.rev.lms.enrollmentassessment.service;

import com.rev.lms.enrollmentassessment.enums.Roles;
import java.security.Principal;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CourseAccessService {
    public record Actor(int getUserId, Roles getRoles, String token) {
        @Override public String toString(){return "Actor[id="+getUserId+", role="+getRoles+"]";}
    }
    private final JdbcTemplate jdbc;
    final AuthenticatedServiceClient courses;
    public CourseAccessService(JdbcTemplate jdbc,@Value("${lms.enrollment.course-url:http://127.0.0.1:8082}") String url) {
        this.jdbc=jdbc; courses=new AuthenticatedServiceClient(url,"Course Service");
    }
    public Actor requireCurrent(Principal principal) {
        if (!(principal instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        int id;
        try { id=Integer.parseInt(jwt.getToken().getSubject()); if(id<=0) throw new NumberFormatException(); }
        catch(NumberFormatException e) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED); }
        String status=jwt.getToken().getClaimAsString("status");
        if(status!=null && !"ACTIVE".equals(status)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var roles=jwt.getAuthorities().stream().map(a->a.getAuthority()).map(a->switch(a){
            case "ROLE_ADMIN" -> Roles.ADMIN; case "ROLE_TEACHER","ROLE_TRAINER" -> Roles.TEACHER;
            case "ROLE_STUDENT","ROLE_LEARNER" -> Roles.STUDENT; default -> null;
        }).filter(java.util.Objects::nonNull).distinct().toList();
        if(roles.size()!=1) throw forbidden();
        return new Actor(id,roles.getFirst(),jwt.getToken().getTokenValue());
    }
    public Actor requireManager(Principal p,int course) {
        Actor a=requireCurrent(p);
        if(a.getRoles()==Roles.STUDENT) throw forbidden();
        Map<?,?> data=courses.get("/api/v1/courses/{id}",a.token(),course);
        if(courses.positiveInteger(data,"classId")!=course || (a.getRoles()!=Roles.ADMIN && courses.positiveInteger(data,"teacherId")!=a.getUserId())) throw forbidden();
        return a;
    }
    public Actor requireEditor(Principal p,int course) {
        Actor a=requireManager(p,course);
        Map<?,?> data=courses.get("/api/v1/courses/{id}",a.token(),course);
        if("ARCHIVED".equals(courses.text(data,"courseStatus")))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Archived courses cannot be changed.");
        return a;
    }
    public Actor requireReader(Principal p,int course) {
        Actor a=requireEnrollment(p,course);
        if(a.getRoles()!=Roles.STUDENT) return a;
        Map<?,?> data=courses.get("/api/v1/courses/{id}",a.token(),course);
        if(courses.positiveInteger(data,"classId")!=course||!"PUBLISHED".equals(courses.text(data,"courseStatus")))throw forbidden();
        return a;
    }
    public Actor requireEnrollment(Principal p,int course) {
        Actor a=requireCurrent(p);
        if(a.getRoles()!=Roles.STUDENT) return requireManager(p,course);
        if(jdbc.queryForList("SELECT student_id FROM student_classes WHERE class_id=? AND student_id=? AND enrollment_status IN ('CONFIRMED','COMPLETED')",Integer.class,course,a.getUserId()).isEmpty()) throw forbidden();
        return a;
    }
    public static ResponseStatusException forbidden(){return new ResponseStatusException(HttpStatus.FORBIDDEN,"Access denied.");}
}
