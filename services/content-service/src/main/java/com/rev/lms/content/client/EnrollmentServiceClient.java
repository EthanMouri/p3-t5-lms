package com.rev.lms.content.client;

import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Checks the authenticated student's own enrollment; no access to enrollment_db. */
@Component
public class EnrollmentServiceClient {
    private static final Set<String> ENROLLMENT_STATUSES =
            Set.of("PENDING", "CONFIRMED", "REJECTED", "COMPLETED");
    private final AuthenticatedServiceClient requests;

    public EnrollmentServiceClient(@Value("${lms.content.enrollment-service-url:http://127.0.0.1:8084}") String baseUrl) {
        this.requests = new AuthenticatedServiceClient(baseUrl, "Enrollment and Assessment Service");
    }

    // GET /api/v1/courses/{courseId}/enrollments/me must resolve the student
    // from the bearer token, not from a request-supplied student ID.
    public boolean hasEnrollment(int courseId, int signedInUserId, String token) {
        Map<?, ?> data;
        try {
            data = requests.get("/api/v1/courses/{courseId}/enrollments/me", token, courseId);
        } catch (ResponseStatusException error) {
            if (error.getStatusCode() == HttpStatus.NOT_FOUND) return false;
            throw error;
        }
        int returnedCourse = requests.positiveInteger(data, "classId");
        int returnedStudent = requests.positiveInteger(data, "studentId");
        String status = requests.text(data, "enrollmentStatus");
        if (returnedCourse != courseId || returnedStudent != signedInUserId
                || !ENROLLMENT_STATUSES.contains(status)) {
            throw requests.unavailable();
        }
        return "CONFIRMED".equals(status) || "COMPLETED".equals(status);
    }
}
