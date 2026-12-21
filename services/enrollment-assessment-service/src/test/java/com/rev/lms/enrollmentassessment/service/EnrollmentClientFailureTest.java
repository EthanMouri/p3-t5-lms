package com.rev.lms.enrollmentassessment.service;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.security.Principal;
import com.rev.lms.enrollmentassessment.enums.Roles;
import com.rev.lms.enrollmentassessment.repository.ModuleSqlRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnrollmentClientFailureTest {
    void expect(int code,Runnable work){assertEquals(code,assertThrows(ResponseStatusException.class,work::run).getStatusCode().value());}
    @Test void httpErrorsAreSafeAndOnlyOutagesRetry() throws Exception {
        try(var f=new LocalServiceHttpFixture()){
            var client=new AuthenticatedServiceClient(f.url(),"Fixture");
            expect(401,()->client.get("/record",null));expect(401,()->client.get("/record"," "));
            assertEquals(0,f.calls.get());
            f.body.set("{\"id\":2}");
            assertEquals(2,client.positiveInteger(client.get("/record","token"),"id"));
            assertEquals("Bearer token",f.bearer.get());
            for(int code:List.of(401,403,404,500,302,204)){
                int before=f.calls.get();f.status.set(code);
                expect(code<500&&code>=400?code:503,()->client.get("/record","token"));
                assertEquals(code<500&&code>=400?1:3,f.calls.get()-before);
            }
            f.status.set(200);f.body.set("invalid JSON");
            expect(503,()->client.get("/record","token"));
        }
    }
    @Test void openCircuitShortCircuitsWithoutHttpRequest() throws Exception {
        try(var f=new LocalServiceHttpFixture()){
            var breaker=AuthenticatedServiceClient.createCircuitBreaker("test");
            breaker.transitionToOpenState();
            var client=new AuthenticatedServiceClient(f.url(),"Fixture",breaker,AuthenticatedServiceClient.createRetry("test"));
            expect(503,()->client.get("/owned","token"));assertEquals(0,f.calls.get());
        }
    }
    @Test void validatesIdentifiersAndNonblankText() {
        var client=new AuthenticatedServiceClient("http://127.0.0.1:1","Fixture");
        assertEquals(3,client.positiveInteger(Map.of("id",3L),"id"));
        assertEquals(1,client.positiveInteger(Map.of("id",1),"id"));
        for(Object invalid:List.of(0,-1,0L,-1L,Long.MAX_VALUE,"1",1.5,true))
            expect(503,()->client.positiveInteger(Map.of("id",invalid),"id"));
        expect(503,()->client.positiveInteger(Map.of(),"id"));
        assertEquals("x",client.text(Map.of("name","x"),"name"));
        expect(503,()->client.text(Map.of("name"," "),"name"));
        expect(503,()->client.text(Map.of("name",1),"name"));
    }
    JwtAuthenticationToken jwt(String id,String... roles){
        return new JwtAuthenticationToken(Jwt.withTokenValue("test").header("alg","RS256").subject(id).build(),
            Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList());
    }
    @Test void accessChecksCourseIdentityAndIgnoresUnrelatedAuthorities() throws Exception {
        try(var f=new LocalServiceHttpFixture()){
            var jdbc=mock(JdbcTemplate.class);
            var access=new CourseAccessService(jdbc,f.url());
            var teacher=jwt("11","ROLE_TEACHER","SCOPE_other");
            assertEquals(Roles.TEACHER,access.requireCurrent(teacher).getRoles());
            assertFalse(access.requireCurrent(teacher).toString().contains("test"));
            var unauthenticated=jwt("11","ROLE_TEACHER");unauthenticated.setAuthenticated(false);
            expect(401,()->access.requireCurrent(unauthenticated));
            f.body.set("{\"classId\":3,\"teacherId\":11,\"courseStatus\":\"PUBLISHED\"}");
            expect(403,()->access.requireManager(teacher,2));
            when(jdbc.queryForList(anyString(),eq(Integer.class),eq(2),eq(31))).thenReturn(List.of(31));
            expect(403,()->access.requireReader(jwt("31","ROLE_STUDENT"),2));
            f.body.set("{\"classId\":2,\"teacherId\":11,\"courseStatus\":\"PUBLISHED\"}");
            assertEquals(11,access.requireReader(teacher,2).getUserId());
            f.body.set("{\"moduleName\":\"Lesson module\"}");
            var repository=new ModuleSqlRepository(new ContentModuleClient(access,f.url()));
            assertEquals("Lesson module",repository.findModule(teacher,2,"mod").orElseThrow().name());
            assertEquals("/api/v1/courses/2/modules/mod/editor",f.path.get());
        }
    }
}
