package com.rev.lms.enrollmentassessment.service;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.nio.charset.StandardCharsets;
import java.io.IOException;

/** Local deterministic HTTP fixture, never calls the running application or an external service. */
final class LocalServiceHttpFixture implements AutoCloseable {
    final AtomicInteger status=new AtomicInteger(200), calls=new AtomicInteger();
    final AtomicReference<String> body=new AtomicReference<>("{}"), bearer=new AtomicReference<>(), path=new AtomicReference<>();
    private final HttpServer server;
    LocalServiceHttpFixture() throws IOException {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{
            calls.incrementAndGet();bearer.set(exchange.getRequestHeaders().getFirst("Authorization"));path.set(exchange.getRequestURI().getPath());
            int code=status.get();byte[] data=body.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");
            if(code==302)exchange.getResponseHeaders().set("Location","/unexpected");
            if(code==204){exchange.sendResponseHeaders(code,-1);exchange.close();}
            else{exchange.sendResponseHeaders(code,data.length);try(var stream=exchange.getResponseBody()){stream.write(data);}}
        });server.start();
    }
    String url(){return "http://127.0.0.1:"+server.getAddress().getPort();}
    @Override public void close(){server.stop(0);}
}
