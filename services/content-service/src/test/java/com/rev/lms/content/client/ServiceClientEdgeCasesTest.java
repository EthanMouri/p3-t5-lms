package com.rev.lms.content.client;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class ServiceClientEdgeCasesTest {
    private HttpServer server;
    private String baseUrl;
    private AuthenticatedServiceClient client;
    private final AtomicReference<Integer> responseStatus = new AtomicReference<>(200);
    private final AtomicReference<String> responseBody = new AtomicReference<>("{}");

    @BeforeEach void setup() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            int status = responseStatus.get();
            byte[] bytes = responseBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            if (status == 302) exchange.getResponseHeaders().set("Location", "/another");
            if (status == 204) exchange.sendResponseHeaders(status, -1);
            else {
                exchange.sendResponseHeaders(status, bytes.length);
                try (var body = exchange.getResponseBody()) { body.write(bytes); }
            }
            exchange.close();
        });
        server.start();
        baseUrl = "http://127.0.0.1:"+server.getAddress().getPort();
        client = new AuthenticatedServiceClient(baseUrl, "Test Service");
    }

    @AfterEach void stop() { if (server != null) server.stop(0); }

    private static void status(HttpStatus expected, Runnable work) {
        assertEquals(expected,assertThrows(ResponseStatusException.class,work::run).getStatusCode());
    }

    @Test void rejectsMissingAuthenticationEmptyResponseRedirectAndRemote401() {
        status(HttpStatus.UNAUTHORIZED,() -> client.get("/test",null));
        status(HttpStatus.UNAUTHORIZED,() -> client.get("/test"," "));
        responseStatus.set(204);
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> client.get("/test","token"));
        responseStatus.set(302);
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> client.get("/test","token"));
        responseStatus.set(401);
        status(HttpStatus.UNAUTHORIZED,() -> client.get("/test","token"));
        responseStatus.set(200);
        responseBody.set("not-json");
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> client.get("/test","token"));
    }

    @Test void requiresNumericIdsWithinIntegerRangeAndNonblankStrings() {
        assertEquals(25,client.positiveInteger(Map.of("id",25L),"id"));
        assertEquals(Integer.MAX_VALUE,client.positiveInteger(Map.of("id",(long)Integer.MAX_VALUE),"id"));
        for (Object value : List.of(0, -1, 0L, -1L, (long)Integer.MAX_VALUE+1, "25", true, 2.5)) {
            status(HttpStatus.SERVICE_UNAVAILABLE,() -> client.positiveInteger(Map.of("id",value),"id"));
        }
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> client.positiveInteger(Collections.emptyMap(),"id"));
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> client.text(Map.of("name",25),"name"));
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> client.text(Map.of("name"," "),"name"));
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> client.text(Collections.emptyMap(),"name"));
    }

    private Document assessment() {
        return new Document("id",99).append("courseId",25).append("moduleId","module-id")
                .append("title","Exam").append("description","Example")
                .append("startAt","2026-01-01T12:00:00Z").append("dueAt","2026-01-01T13:00:00Z")
                .append("timeLimitMinutes",20).append("maxAttempts",2).append("questionCount",5)
                .append("attemptsRemaining",1).append("latestScore",null).append("activeAttemptId",null)
                .append("completed",false).append("archived",false).append("version",1)
                .append("publicationStatus","Published");
    }

    @Test void checksEveryAssessmentSummaryFieldBeforeReturningMetadata() {
        var remote = new AssessmentServiceClient(baseUrl);
        responseBody.set(new Document("99",null).toJson());
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> remote.forCourse(25,false,"token"));
        responseBody.set(new Document("0",assessment().append("id",0)).toJson());
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> remote.forCourse(25,false,"token"));
        for (Document summary : List.of(
                assessment().append("id",100),
                assessment().append("courseId",26),
                assessment().append("moduleId",null),
                assessment().append("moduleId"," "),
                assessment().append("title",null),
                assessment().append("title"," "),
                assessment().append("publicationStatus",null),
                assessment().append("publicationStatus","Unknown"))) {
            responseBody.set(new Document("99",summary).toJson());
            status(HttpStatus.SERVICE_UNAVAILABLE,() -> remote.forCourse(25,false,"token"));
        }
        responseBody.set(new Document("99",assessment().append("archived",true)).toJson());
        assertTrue(remote.forCourse(25,true,"token").isEmpty());
    }

    @Test void mismatchedEnrollmentCourseAndUnknownStatusesFailClosed() {
        var enrollment = new EnrollmentServiceClient(baseUrl);
        responseBody.set(new Document("classId",26).append("studentId",12).append("enrollmentStatus","CONFIRMED").toJson());
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> enrollment.hasEnrollment(25,12,"token"));
        responseBody.set(new Document("classId",25).append("studentId",12).append("enrollmentStatus","UNKNOWN").toJson());
        status(HttpStatus.SERVICE_UNAVAILABLE,() -> enrollment.hasEnrollment(25,12,"token"));
    }
}
