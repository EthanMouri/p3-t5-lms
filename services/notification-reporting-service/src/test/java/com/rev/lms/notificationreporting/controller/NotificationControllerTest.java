package com.rev.lms.notificationreporting.controller;
import com.rev.lms.notificationreporting.domain.*;
import com.rev.lms.notificationreporting.dto.*;
import com.rev.lms.notificationreporting.service.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.validation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class NotificationControllerTest {
    private Jwt token(String id) {return Jwt.withTokenValue("token").header("alg","RS256").subject(id).build();}
    private JwtAuthenticationToken actor(Jwt token,String role) {return new JwtAuthenticationToken(token,List.of(new SimpleGrantedAuthority("ROLE_"+role)));}
    @Test void controllersDeriveOwnerAndPrivilegesFromJwt() {
        var service=mock(NotificationService.class);var controller=new NotificationController(service);
        var jwt=token("31");var student=actor(jwt,"STUDENT");var teacher=actor(jwt,"TEACHER");var admin=actor(jwt,"ADMIN");
        controller.inbox(jwt);verify(service).inbox(31);
        controller.unreadCount(jwt);verify(service).unreadCount(31);
        controller.markRead(3,jwt);verify(service).markRead(3,31);
        controller.markAllRead(jwt);verify(service).markAllRead(31);
        controller.sent(jwt);verify(service).sent(31);
        var request=new CreateNotificationRequest("Title","Message",NotificationType.REMINDER,Audience.ALL,null,null,null);
        controller.create(request,jwt,admin);verify(service).create(request,31,true,false,"token");
        controller.create(request,jwt,teacher);verify(service).create(request,31,false,true,"token");
        controller.create(request,jwt,student);controller.create(request,jwt,null);verify(service,times(2)).create(request,31,false,false,"token");
        controller.delete(3,jwt,admin);verify(service).delete(3,31,true);
        controller.delete(3,jwt,teacher);verify(service).delete(3,31,false);
        assertEquals(401,assertThrows(ResponseStatusException.class,()->controller.inbox(null)).getStatusCode().value());
        assertEquals(401,assertThrows(ResponseStatusException.class,()->controller.inbox(token("invalid"))).getStatusCode().value());
        var reports=mock(ReportService.class);new ReportController(reports).summary(jwt);verify(reports).summary("token");
    }
    @Test void validationAndStatusResponsesHaveUsefulMessages() {
        var handler=new ApiExceptionHandler();
        var invalid=mock(MethodArgumentNotValidException.class);var binding=new BeanPropertyBindingResult(new Object(),"request");
        when(invalid.getBindingResult()).thenReturn(binding);
        assertEquals("Validation failed",handler.validation(invalid).getBody().get("message"));
        binding.addError(new FieldError("request","title","Title required"));
        assertEquals(400,handler.validation(invalid).getStatusCode().value());
        assertEquals("Title required",handler.validation(invalid).getBody().get("message"));
        assertEquals("Missing",handler.responseStatus(new ResponseStatusException(HttpStatus.NOT_FOUND,"Missing")).getBody().get("message"));
        assertEquals("Not Found",handler.responseStatus(new ResponseStatusException(HttpStatus.NOT_FOUND)).getBody().get("message"));
        assertEquals(500,handler.responseStatus(new ResponseStatusException(HttpStatusCode.valueOf(499),"Unknown")).getStatusCode().value());
    }
}
