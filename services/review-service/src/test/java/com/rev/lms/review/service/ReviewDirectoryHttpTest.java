package com.rev.lms.review.service;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;
import static org.junit.jupiter.api.Assertions.*;
class ReviewDirectoryHttpTest {
    @Test void fetchesNamesInBatchesAndRejectsWrongCourse() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var body=new AtomicReference<>("{\"classId\":2,\"className\":\"Java\",\"teacherId\":11,\"instructorDisplayName\":\"Teacher\"}");
        var batches=new AtomicInteger();var auth=new AtomicReference<String>();
        var people=new AtomicReference<>("[{\"userId\":31,\"firstName\":\"Alice\",\"lastName\":\"Student\"}]");
        server.createContext("/api/v1/courses",exchange->{auth.set(exchange.getRequestHeaders().getFirst("Authorization"));reply(exchange,body.get());});
        server.createContext("/api/auth/directory",exchange->{batches.incrementAndGet();reply(exchange,people.get());});
        server.start();
        try {
            String url="http://127.0.0.1:"+server.getAddress().getPort();
            var client=new ReviewDirectoryClient(url,url);
            assertEquals("Java",client.course(2,"token").className());assertEquals("Bearer token",auth.get());
            assertThrows(RestClientException.class,()->client.course(3,"token"));
            body.set("");assertThrows(RestClientException.class,()->client.course(2,"token"));
            assertTrue(client.names(Set.of(),"token").isEmpty());assertEquals(0,batches.get());
            var ids=new LinkedHashSet<Integer>();for(int i=1;i<=501;i++) ids.add(i);
            assertEquals(Map.of(31,"Alice Student"),client.names(ids,"token"));assertEquals(2,batches.get());
            people.set("");assertTrue(client.names(Set.of(31),"token").isEmpty());
        } finally {server.stop(0);}
    }
    private void reply(com.sun.net.httpserver.HttpExchange exchange,String value)throws java.io.IOException {
        byte[] data=value.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");
        exchange.sendResponseHeaders(200,data.length==0?-1:data.length);if(data.length>0) exchange.getResponseBody().write(data);exchange.close();
    }
}
