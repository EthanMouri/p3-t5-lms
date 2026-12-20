package com.rev.lms.review.service;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.core.ParameterizedTypeReference;

@Component
public class ReviewDirectoryClient {
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
    public record CourseInfo(int classId, String className, int teacherId, String instructorDisplayName) {}
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
    public record UserInfo(int userId, String firstName, String lastName) {
        String displayName() { return (firstName + " " + lastName).strip(); }
    }
    private final RestClient identity;
    private final RestClient courses;
    public ReviewDirectoryClient(@Value("${lms.review.identity-url:http://127.0.0.1:8081}") String identityUrl,
            @Value("${lms.review.course-url:http://127.0.0.1:8082}") String courseUrl) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(Duration.ofSeconds(2));
        identity = RestClient.builder().baseUrl(identityUrl).requestFactory(factory).build();
        courses = RestClient.builder().baseUrl(courseUrl).requestFactory(factory).build();
    }
    public CourseInfo course(int courseId, String token) {
        CourseInfo result = courses.get().uri("/api/v1/courses/{id}", courseId)
                .headers(h -> h.setBearerAuth(token)).retrieve().body(CourseInfo.class);
        if (result == null || result.classId() != courseId) throw new RestClientException("Invalid course data");
        return result;
    }
    public Map<Integer,String> names(Set<Integer> ids, String token) {
        if (ids.isEmpty()) return Map.of();
        var result = new HashMap<Integer,String>();
        var list = new ArrayList<>(ids);
        for (int start=0; start<list.size(); start+=500) {
            String joined = String.join(",", list.subList(start, Math.min(start+500,list.size())).stream().map(String::valueOf).toList());
            var people = identity.get().uri("/api/auth/directory?ids={ids}", joined)
                    .headers(h -> h.setBearerAuth(token)).retrieve()
                    .body(new ParameterizedTypeReference<List<UserInfo>>() {});
            if (people != null) people.forEach(person -> result.put(person.userId(),person.displayName()));
        }
        return result;
    }
}
