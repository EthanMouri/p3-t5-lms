package com.rev.lms.course.client;

import com.rev.lms.course.security.CourseActor;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IdentityProfileClientTest {
    @Test
    void resolvesOnlyVerifiedOwnProfileAndFallsBackOnMissingOrUnavailableData() throws Exception {
        var response = new AtomicReference<>("{\"userId\":8,\"firstName\":\"Alex\",\"lastName\":\"Teacher\"}");
        var authorization = new AtomicReference<String>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/auth/me", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            String value = response.get();
            if (value.equals("unavailable")) {
                exchange.sendResponseHeaders(503, -1);
                exchange.close();
                return;
            }
            if (value.equals("empty")) {
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
                return;
            }
            byte[] data = value.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, data.length);
            try (var body = exchange.getResponseBody()) { body.write(data); }
        });
        server.start();
        try {
            var actor = new CourseActor(8, CourseActor.Role.TEACHER, "test-bearer");
            var client = new IdentityProfileClient("http://127.0.0.1:" + server.getAddress().getPort());
            assertEquals("Alex Teacher", client.ownName(actor).orElseThrow());
            assertEquals("Bearer test-bearer", authorization.get());
            for (String value : new String[]{
                    "empty", "unavailable", "{\"userId\":99,\"firstName\":\"Wrong\",\"lastName\":\"User\"}",
                    "{\"userId\":8,\"lastName\":\"Teacher\"}",
                    "{\"userId\":8,\"firstName\":\"Alex\"}",
                    "{\"userId\":8,\"firstName\":\" \",\"lastName\":\" \"}"}) {
                response.set(value);
                assertTrue(client.ownName(actor).isEmpty(), value);
            }
        } finally {
            server.stop(0);
        }
    }
}
