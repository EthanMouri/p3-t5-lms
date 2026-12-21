package com.rev.lms.content.client;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class AssessmentModuleDeletionClientTest {
    @Test void reservesAndReleasesThroughAssessmentOwnerAndFailsClosed() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var status=new AtomicInteger(204);var method=new AtomicReference<String>();
        var token=new AtomicReference<String>();
        server.createContext("/api/v1/assessments/courses/2/modules/module/deletion",exchange->{
            token.set(exchange.getRequestHeaders().getFirst("Authorization"));
            method.set(exchange.getRequestMethod());exchange.sendResponseHeaders(status.get(),-1);exchange.close();
        });
        server.start();
        var client=new AssessmentModuleDeletionClient("http://127.0.0.1:"+server.getAddress().getPort());
        try {
            client.reserve(2,"module","token");assertEquals("PUT",method.get());
            client.release(2,"module","token");assertEquals("DELETE",method.get());
            assertEquals("Bearer token",token.get());
            for(int code:List.of(409,401,403,500,404)){
                status.set(code);assertEquals(code==500||code==404?503:code,assertThrows(ResponseStatusException.class,()->client.reserve(2,"module","token")).getStatusCode().value());
            }
        }finally{server.stop(0);}
        assertEquals(503,assertThrows(ResponseStatusException.class,()->client.reserve(2,"module","token")).getStatusCode().value());
    }
}
