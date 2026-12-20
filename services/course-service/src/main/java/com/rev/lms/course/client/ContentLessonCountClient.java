package com.rev.lms.course.client;

import com.rev.lms.course.model.Course;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class ContentLessonCountClient {
    private final RestClient client;
    public ContentLessonCountClient(@Value("${lms.course.content-url:http://127.0.0.1:8083}") String url) {
        var factory=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(Duration.ofSeconds(2));
        client=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    public List<Course> withCounts(List<Course> courses,Authentication authentication) {
        if (courses.isEmpty() || !(authentication instanceof JwtAuthenticationToken jwt)) return courses;
        var result=new ArrayList<Course>();
        for (int start=0;start<courses.size();start+=100) {
            var batch=courses.subList(start,Math.min(start+100,courses.size()));
            String ids=String.join(",",batch.stream().map(course -> String.valueOf(course.classId())).toList());
            try {
                var counts=client.get().uri("/api/v1/content/published-lesson-counts?courseIds={ids}",ids)
                        .headers(h -> h.setBearerAuth(jwt.getToken().getTokenValue())).retrieve()
                        .body(new ParameterizedTypeReference<Map<Integer,Integer>>() {});
                for (Course course:batch) result.add(withCount(course,counts==null?null:counts.get(course.classId())));
            } catch (RestClientException failure) {
                // Course metadata remains usable during a Content Service outage.
                result.addAll(batch);
            }
        }
        return result;
    }
    private Course withCount(Course course,Integer count) {
        if (count==null || count<0) return course;
        return new Course(course.classId(),course.className(),course.classCategory(),course.teacherId(),
                course.description(),count,course.durationHours(),course.startDate(),course.endDate(),course.createdAt(),
                course.createdBy(),course.updatedAt(),course.modifiedBy(),course.courseStatus(),course.level(),
                course.publishedAt(),course.instructorDisplayName());
    }
}
