package com.rev.lms.course.client;
import com.rev.lms.course.model.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import static org.junit.jupiter.api.Assertions.*;

class ContentLessonCountClientTest {
    @Test void enrichesAuthenticatedCatalogAndPreservesFallback() throws Exception {
        var response=new AtomicReference<>("{\"2\":7}");
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/v1/content/published-lesson-counts",exchange->{
            if ("FAIL".equals(response.get())) { exchange.sendResponseHeaders(503,-1); exchange.close(); return; }
            if ("EMPTY".equals(response.get())) { exchange.sendResponseHeaders(204,-1); exchange.close(); return; }
            byte[] data=response.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(200,data.length);
            try(var body=exchange.getResponseBody()){body.write(data);}
        });
        server.start();
        try {
            var client=new ContentLessonCountClient("http://127.0.0.1:"+server.getAddress().getPort());
            var token=new JwtAuthenticationToken(Jwt.withTokenValue("token").header("alg","RS256").subject("11").build());
            var course=new Course(2,"Java","Computer Science",11,"",99,10,LocalDate.now(),LocalDate.now(),
                LocalDate.now(),11,null,null,CourseStatus.PUBLISHED,null,null,"Mira Park");
            assertEquals(7,client.withCounts(List.of(course),token).getFirst().lessonCount());
            assertSame(course,client.withCounts(List.of(course),null).getFirst());
            assertTrue(client.withCounts(List.of(),token).isEmpty());
            for(String value:List.of("FAIL","EMPTY","{}","{\"2\":-1}")) {
                response.set(value);assertSame(course,client.withCounts(List.of(course),token).getFirst());
            }
            response.set("{\"2\":7}");
            assertEquals(101,client.withCounts(Collections.nCopies(101,course),token).size());
        } finally {server.stop(0);}
    }
}
