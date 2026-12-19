package com.rev.lms.content.client;

import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Course details remain authoritative in Course Service, not in MongoDB. */
@Component
public class CourseServiceClient {
    public record CourseDetails(int classId, String className, int teacherId, String courseStatus) {}

    private static final Set<String> COURSE_STATUSES = Set.of("DRAFT", "PUBLISHED", "ARCHIVED");
    private final AuthenticatedServiceClient requests;

    public CourseServiceClient(@Value("${lms.content.course-service-url:http://127.0.0.1:8082}") String baseUrl) {
        this.requests = new AuthenticatedServiceClient(baseUrl, "Course Service");
    }

    // Service contract: GET /api/v1/courses/{courseId}
    // The signed-in caller must receive the class ID, name, owner ID and current publication status.
    public CourseDetails getCourse(int courseId, String token) {
        Map<?, ?> data = requests.get("/api/v1/courses/{courseId}", token, courseId);
        int returnedId = requests.positiveInteger(data, "classId");
        String name = requests.text(data, "className");
        int teacherId = requests.positiveInteger(data, "teacherId");
        String status = requests.text(data, "courseStatus");
        if (returnedId != courseId || !COURSE_STATUSES.contains(status)) {
            throw requests.unavailable();
        }
        return new CourseDetails(returnedId, name, teacherId, status);
    }
}
