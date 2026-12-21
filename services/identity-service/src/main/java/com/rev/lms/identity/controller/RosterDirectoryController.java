package com.rev.lms.identity.controller;

import com.rev.lms.identity.repository.UserRepository;
import java.util.List;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class RosterDirectoryController {
    public record Entry(int userId,String name,String email) {}
    private final UserRepository users;
    private final RestClient enrollment;
    public RosterDirectoryController(UserRepository users,@Value("${lms.identity.enrollment-url:http://127.0.0.1:8084}") String url) {
        this.users=users;
        var factory=new JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        enrollment=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    @GetMapping("/api/auth/directory/courses/{courseId}/roster")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER','TRAINER')")
    public List<Entry> roster(JwtAuthenticationToken actor,@PathVariable int courseId) {
        List<Integer> ids;
        try {
            ids=enrollment.get().uri("/api/v1/courses/{id}/roster-ids",courseId)
                    .headers(h->h.setBearerAuth(actor.getToken().getTokenValue())).retrieve()
                    .body(new ParameterizedTypeReference<List<Integer>>(){});
        } catch(RestClientResponseException e) {
            if(e.getStatusCode().value()==403 || e.getStatusCode().value()==401 || e.getStatusCode().value()==404)
                throw new ResponseStatusException(e.getStatusCode(),"Roster access denied.");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Enrollment directory unavailable.");
        } catch(RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Enrollment directory unavailable.");
        }
        if(ids==null)throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Enrollment directory unavailable.");
        return users.findAllById(ids).stream().map(u->new Entry(u.getUserId(),u.getFirstName()+" "+u.getLastName(),u.getEmail())).toList();
    }
}
