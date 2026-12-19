package com.rev.lms.content.client;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ServiceClientTest {
    private static final String TOKEN = "test-signed-token";
    private HttpServer server;
    private String baseUrl;
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> query = new AtomicReference<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    @Test
    void courseRequestForwardsTokenAndReadsAuthoritativeMetadata() {
        reply("/api/v1/courses/25", 200, """
                {"classId":25,"className":"Example course","teacherId":8,"courseStatus":"PUBLISHED"}
                """);
        var course = new CourseServiceClient(baseUrl).getCourse(25, TOKEN);
        assertEquals(25, course.classId());
        assertEquals("Example course", course.className());
        assertEquals(8, course.teacherId());
        assertEquals("PUBLISHED", course.courseStatus());
        assertEquals("Bearer " + TOKEN, authorization.get());
        assertEquals("GET", method.get());
        assertNull(query.get());
    }

    @Test
    void wrongCourseIdCannotBeAccepted() {
        reply("/api/v1/courses/25", 200,
                "{\"classId\":26,\"className\":\"Other\",\"teacherId\":8,\"courseStatus\":\"PUBLISHED\"}");
        status(HttpStatus.SERVICE_UNAVAILABLE, () -> new CourseServiceClient(baseUrl).getCourse(25, TOKEN));
    }

    @Test
    void incompleteCourseResponseCannotGrantAccess() {
        reply("/api/v1/courses/25", 200, "{\"classId\":25,\"className\":\"Example\"}");
        status(HttpStatus.SERVICE_UNAVAILABLE, () -> new CourseServiceClient(baseUrl).getCourse(25, TOKEN));
    }

    @Test
    void unknownCourseStatusFailsClosed() {
        reply("/api/v1/courses/25", 200,
                "{\"classId\":25,\"className\":\"Example\",\"teacherId\":8,\"courseStatus\":\"UNKNOWN\"}");
        status(HttpStatus.SERVICE_UNAVAILABLE, () -> new CourseServiceClient(baseUrl).getCourse(25, TOKEN));
    }

    @Test
    void missingCourseIsNotFound() {
        reply("/api/v1/courses/25", 404, "{}");
        status(HttpStatus.NOT_FOUND, () -> new CourseServiceClient(baseUrl).getCourse(25, TOKEN));
    }

    @Test
    void enrollmentChecksOnlyTheCurrentUserAndCourse() {
        enrollment("CONFIRMED", 12, 25);
        assertTrue(new EnrollmentServiceClient(baseUrl).hasEnrollment(25, 12, TOKEN));
        assertEquals("Bearer " + TOKEN, authorization.get());
        assertNull(query.get());
    }

    @Test
    void completedEnrollmentStillAllowsReading() {
        enrollment("COMPLETED", 12, 25);
        assertTrue(new EnrollmentServiceClient(baseUrl).hasEnrollment(25, 12, TOKEN));
    }

    @Test
    void pendingEnrollmentDoesNotAuthorizeContent() {
        enrollment("PENDING", 12, 25);
        assertFalse(new EnrollmentServiceClient(baseUrl).hasEnrollment(25, 12, TOKEN));
    }

    @Test
    void rejectedEnrollmentDoesNotAuthorizeContent() {
        enrollment("REJECTED", 12, 25);
        assertFalse(new EnrollmentServiceClient(baseUrl).hasEnrollment(25, 12, TOKEN));
    }

    @Test
    void enrollmentForAnotherStudentCannotAuthorizeContent() {
        enrollment("CONFIRMED", 13, 25);
        status(HttpStatus.SERVICE_UNAVAILABLE, () -> new EnrollmentServiceClient(baseUrl).hasEnrollment(25, 12, TOKEN));
    }

    @Test
    void missingEnrollmentDoesNotAuthorizeContent() {
        reply("/api/v1/courses/25/enrollments/me", 404, "{}");
        assertFalse(new EnrollmentServiceClient(baseUrl).hasEnrollment(25, 12, TOKEN));
    }

    @Test
    void remotePermissionDenialIsNotOverridden() {
        reply("/api/v1/courses/25/enrollments/me", 403, "{}");
        status(HttpStatus.FORBIDDEN, () -> new EnrollmentServiceClient(baseUrl).hasEnrollment(25, 12, TOKEN));
    }

    @Test
    void unavailableServiceDoesNotAuthorizeContent() {
        reply("/api/v1/courses/25", 503, "{\"error\":\"private downstream detail\"}");
        var error = assertThrows(ResponseStatusException.class,
                () -> new CourseServiceClient(baseUrl).getCourse(25, TOKEN));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        assertFalse(error.getReason().contains("private downstream detail"));
    }

    @Test
    void redirectsDoNotForwardCredentials() {
        server.createContext("/api/v1/courses/25", exchange -> {
            exchange.getResponseHeaders().set("Location", baseUrl + "/redirect");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        reply("/redirect", 200, "{}");
        status(HttpStatus.SERVICE_UNAVAILABLE, () -> new CourseServiceClient(baseUrl).getCourse(25, TOKEN));
        assertNull(authorization.get());
    }

    @Test
    void noTokenMeansNoNetworkRequest() {
        reply("/api/v1/courses/25", 200, "{}");
        status(HttpStatus.UNAUTHORIZED, () -> new CourseServiceClient(baseUrl).getCourse(25, ""));
        assertNull(method.get());
    }

    private void enrollment(String status, int studentId, int courseId) {
        reply("/api/v1/courses/25/enrollments/me", 200,
                "{\"classId\":" + courseId + ",\"studentId\":" + studentId
                        + ",\"enrollmentStatus\":\"" + status + "\"}");
    }

    private void reply(String path, int code, String response) {
        server.createContext(path, exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            method.set(exchange.getRequestMethod());
            query.set(exchange.getRequestURI().getRawQuery());
            byte[] data = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, data.length);
            try (var stream = exchange.getResponseBody()) {
                stream.write(data);
            }
        });
    }

    private static void status(HttpStatus expected, Runnable operation) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, operation::run).getStatusCode());
    }
}
