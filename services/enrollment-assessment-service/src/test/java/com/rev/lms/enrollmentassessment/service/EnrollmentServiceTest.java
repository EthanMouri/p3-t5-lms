package com.rev.lms.enrollmentassessment.service;
import com.rev.lms.enrollmentassessment.enums.Roles;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.*;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class EnrollmentServiceTest {
    final JdbcTemplate jdbc=mock(JdbcTemplate.class);
    final CourseAccessService access=mock(CourseAccessService.class);
    final EnrollmentEvents events=mock(EnrollmentEvents.class);
    final Principal principal=mock(Principal.class);
    final EnrollmentService service=new EnrollmentService(jdbc,access,events,new ObjectMapper(),new SimpleMeterRegistry());
    @Test void learnerRequestReturnsPendingAndEnqueuesValidation(){
        when(access.requireCurrent(principal)).thenReturn(new CourseAccessService.Actor(31,Roles.STUDENT,"test"));
        when(jdbc.queryForList(anyString(),eq(8),eq(31))).thenReturn(List.of(Map.of("enrollment_status","PENDING")));
        var response=service.request(principal,8);
        assertEquals("PENDING",response.get("enrollmentStatus"));
        verify(events).emit(eq("ValidateCourse"),eq("8-31"),anyMap());
    }
    @Test void teacherCannotEnroll(){
        when(access.requireCurrent(principal)).thenReturn(new CourseAccessService.Actor(12,Roles.TEACHER,"test"));
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.request(principal,8)).getStatusCode().value());
        verifyNoInteractions(jdbc,events);
    }
    @Test void learnerCannotReadAnotherEnrollment(){
        when(access.requireCurrent(principal)).thenReturn(new CourseAccessService.Actor(31,Roles.STUDENT,"test"));
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.byId(principal,"8-32")).getStatusCode().value());
        verifyNoInteractions(jdbc,events);
    }
}
