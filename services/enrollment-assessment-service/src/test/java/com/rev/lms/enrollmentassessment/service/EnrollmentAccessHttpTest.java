package com.rev.lms.enrollmentassessment.service;
import com.rev.lms.enrollmentassessment.enums.Roles;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnrollmentAccessHttpTest {
    private JwtAuthenticationToken jwt(String id,String status,String... roles){
        var builder=Jwt.withTokenValue("test").header("alg","RS256").subject(id);
        if(status!=null)builder.claim("status",status);
        return new JwtAuthenticationToken(builder.build(),Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList());
    }
    @Test void checksRealCourseResponsesAndEnrollmentBeforeGrantingAccess() throws Exception {
        var sv=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var state=new AtomicReference<>("PUBLISHED");
        sv.createContext("/api/v1/courses/2",exchange->{
            assertEquals("Bearer test",exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body=new tools.jackson.databind.ObjectMapper().writeValueAsBytes(Map.of("classId",2,"teacherId",11,"courseStatus",state.get()));
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(200,body.length);try(var out=exchange.getResponseBody()){out.write(body);}
        });
        sv.start();
        try{
            var jdbc=mock(JdbcTemplate.class);
            when(jdbc.queryForList(anyString(),eq(Integer.class),eq(2),eq(31))).thenReturn(List.of(31));
            var access=new CourseAccessService(jdbc,"http://127.0.0.1:"+sv.getAddress().getPort());
            var teacher=jwt("11","ACTIVE","ROLE_TEACHER");
            var learner=jwt("31","ACTIVE","ROLE_STUDENT");
            assertEquals(Roles.TEACHER,access.requireEditor(teacher,2).getRoles());
            assertEquals(Roles.STUDENT,access.requireReader(learner,2).getRoles());
            assertEquals(Roles.ADMIN,access.requireManager(jwt("9",null,"ROLE_ADMIN"),2).getRoles());
            assertThrows(ResponseStatusException.class,()->access.requireManager(learner,2));
            assertThrows(ResponseStatusException.class,()->access.requireManager(jwt("12","ACTIVE","ROLE_TEACHER"),2));
            assertThrows(ResponseStatusException.class,()->access.requireEnrollment(jwt("32","ACTIVE","ROLE_STUDENT"),2));
            assertThrows(ResponseStatusException.class,()->access.requireCurrent(null));
            for(String id:List.of("0","invalid"))assertThrows(ResponseStatusException.class,()->access.requireCurrent(jwt(id,"ACTIVE","ROLE_STUDENT")));
            assertThrows(ResponseStatusException.class,()->access.requireCurrent(jwt("31","INACTIVE","ROLE_STUDENT")));
            assertThrows(ResponseStatusException.class,()->access.requireCurrent(jwt("31","ACTIVE","ROLE_OTHER")));
            assertThrows(ResponseStatusException.class,()->access.requireCurrent(jwt("31","ACTIVE","ROLE_STUDENT","ROLE_ADMIN")));
            assertEquals(Roles.TEACHER,access.requireCurrent(jwt("11","ACTIVE","ROLE_TRAINER")).getRoles());
            assertEquals(Roles.STUDENT,access.requireCurrent(jwt("31","ACTIVE","ROLE_LEARNER")).getRoles());
            state.set("ARCHIVED");
            assertThrows(ResponseStatusException.class,()->access.requireEditor(teacher,2));
            assertThrows(ResponseStatusException.class,()->access.requireReader(learner,2));
            assertEquals(31,access.requireEnrollment(learner,2).getUserId());
        }finally{sv.stop(0);}
    }
}
