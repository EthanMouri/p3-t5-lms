package com.rev.lms.notificationreporting.service;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class NotificationDirectoryClient {
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
    public record Person(int userId, String role) {}
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
    public record Course(int classId, int teacherId, String courseStatus) {}
    private final RestClient identity, courses, reviews, enrollment;
    public NotificationDirectoryClient(@Value("${lms.notifications.identity-url:http://127.0.0.1:8081}") String identityUrl,
            @Value("${lms.notifications.course-url:http://127.0.0.1:8082}") String courseUrl,
            @Value("${lms.notifications.review-url:http://127.0.0.1:8085}") String reviewUrl,
            @Value("${lms.notifications.enrollment-url:http://127.0.0.1:8084}") String enrollmentUrl) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(Duration.ofSeconds(2));
        identity = RestClient.builder().baseUrl(identityUrl).requestFactory(factory).build();
        courses = RestClient.builder().baseUrl(courseUrl).requestFactory(factory).build();
        reviews = RestClient.builder().baseUrl(reviewUrl).requestFactory(factory).build();
        enrollment = RestClient.builder().baseUrl(enrollmentUrl).requestFactory(factory).build();
    }
    public List<Person> people(String token) {
        return get(identity,"/api/v1/admin/users/directory",token,new ParameterizedTypeReference<List<Person>>() {});
    }
    public boolean exists(int id,String token) {
        return get(identity,"/api/auth/directory?ids="+id,token,new ParameterizedTypeReference<List<Person>>() {})
                .stream().anyMatch(person -> person.userId()==id);
    }
    public Course course(int id,String token) {
        return get(courses,"/api/v1/courses/"+id,token,new ParameterizedTypeReference<Course>() {});
    }
    public List<Course> manageableCourses(String token) {
        return get(courses,"/api/v1/courses/mine",token,new ParameterizedTypeReference<List<Course>>() {});
    }
    public long reviewCount(String token) {
        return get(reviews,"/api/v1/admin/reviews/count",token,new ParameterizedTypeReference<Long>() {});
    }
    public long assessmentCount(String token) {
        return get(enrollment,"/api/v1/admin/assessments/count",token,new ParameterizedTypeReference<Long>() {});
    }
    public long enrollmentCount(String token) {
        return get(enrollment,"/api/v1/admin/enrollments/count",token,new ParameterizedTypeReference<Long>() {});
    }
    private static <T> T get(RestClient client,String path,String token,ParameterizedTypeReference<T> type) {
        try {
            T value=client.get().uri(path).headers(h -> h.setBearerAuth(token)).retrieve().body(type);
            if (value==null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Service returned no data");
            return value;
        } catch (RestClientResponseException err) {
            if (err.getStatusCode().value()==404 || err.getStatusCode().value()==403 || err.getStatusCode().value()==401)
                throw new ResponseStatusException(err.getStatusCode(),"Requested recipient or course is unavailable");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Directory is temporarily unavailable");
        } catch (RestClientException err) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Directory is temporarily unavailable");
        }
    }
}
