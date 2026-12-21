package com.rev.lms.notificationreporting.service;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class NotificationDirectoryHttpTest {
    @Test void directoryCallsPreserveAuthorizationAndUnavailableStatus() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var status=new AtomicInteger(200);var auth=new AtomicReference<String>();var empty=new AtomicBoolean(false);
        server.createContext("/",exchange->{
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            String path=exchange.getRequestURI().getPath();
            String body=path.endsWith("/directory")?"[{\"userId\":31,\"role\":\"STUDENT\"}]":
                path.endsWith("/mine")?"[{\"classId\":2,\"teacherId\":11,\"courseStatus\":\"PUBLISHED\"}]":
                path.endsWith("/count")?"271":"{\"classId\":2,\"teacherId\":11,\"courseStatus\":\"PUBLISHED\"}";
            byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(status.get(),empty.get()?-1:bytes.length);
            if(!empty.get())exchange.getResponseBody().write(bytes);exchange.close();
        });
        server.start();
        String url="http://127.0.0.1:"+server.getAddress().getPort();
        var directory=new NotificationDirectoryClient(url,url,url,url);
        try {
            assertEquals(31,directory.people("token").getFirst().userId());assertEquals("Bearer token",auth.get());
            assertTrue(directory.exists(31,"token"));assertFalse(directory.exists(32,"token"));
            assertEquals(11,directory.course(2,"token").teacherId());assertEquals(2,directory.manageableCourses("token").getFirst().classId());
            assertEquals(271,directory.reviewCount("token"));
            assertEquals(271,directory.enrollmentCount("token"));
            assertEquals(271,directory.assessmentCount("token"));
            for(int code:new int[]{401,403,404,500}) {
                status.set(code);assertEquals(code==500?503:code,assertThrows(ResponseStatusException.class,()->directory.people("token")).getStatusCode().value());
            }
            status.set(200);empty.set(true);assertEquals(503,assertThrows(ResponseStatusException.class,()->directory.people("token")).getStatusCode().value());
        } finally {server.stop(0);}
        assertEquals(503,assertThrows(ResponseStatusException.class,()->directory.people("token")).getStatusCode().value());
    }
}
