package com.rev.lms.content.client;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class AssessmentServiceClientTest {
    private static final String MODULE = "29b39d09-c8df-47c1-9b27-a9fd24f82988";
    private HttpServer server;
    private AssessmentServiceClient client;
    private final AtomicReference<String> query = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        client = new AssessmentServiceClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    @Test
    void deserializesOriginalAssessmentSummaryAndForwardsToken() {
        respond(200, summary(25, "Published"));
        var result = client.forCourse(25, false, "token");
        var assessment = result.get(99);
        assertNotNull(assessment);
        assertEquals(MODULE, assessment.moduleId());
        assertEquals(99, assessment.id());
        assertEquals("Exam", assessment.title());
        assertEquals(8, assessment.latestScore().earnedPoints());
        assertEquals("editing=false", query.get());
        assertEquals("Bearer token", authorization.get());
    }

    @Test
    void learnerResponseNeverIncludesDraftMetadata() {
        respond(200, summary(25, "Draft"));
        assertTrue(client.forCourse(25, false, "token").isEmpty());
    }

    @Test
    void editorReceivesExistingDraftSummary() {
        respond(200, summary(25, "Draft changes"));
        assertEquals("Draft changes", client.forCourse(25, true, "token").get(99).publicationStatus());
        assertEquals("editing=true", query.get());
    }

    @Test
    void rejectsAssessmentFromAnotherCourse() {
        respond(200, summary(26, "Published"));
        var error = assertThrows(ResponseStatusException.class, () -> client.forCourse(25, false, "token"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }

    @Test
    void remoteFailureIsNotAnEmptyAssessmentList() {
        respond(503, "{}");
        var error = assertThrows(ResponseStatusException.class, () -> client.forCourse(25, false, "token"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }

    private void respond(int status, String json) {
        server.createContext("/api/v1/courses/25/assessments", exchange -> {
            query.set(exchange.getRequestURI().getRawQuery());
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (var stream = exchange.getResponseBody()) {
                stream.write(bytes);
            }
        });
    }

    private static String summary(int course, String publicationStatus) {
        return """
                {"99":{"id":99,"courseId":%d,"moduleId":"%s","title":"Exam","description":"Example",
                "startAt":"2026-01-01T12:00:00Z","dueAt":"2026-01-01T13:00:00Z","timeLimitMinutes":20,
                "maxAttempts":2,"questionCount":5,"attemptsRemaining":1,"latestScore":{"earnedPoints":8,"totalPoints":10},
                "activeAttemptId":null,"completed":true,"archived":false,"version":1,"publicationStatus":"%s"}}
                """.formatted(course, MODULE, publicationStatus);
    }
}
