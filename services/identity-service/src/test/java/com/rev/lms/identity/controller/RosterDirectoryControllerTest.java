package com.rev.lms.identity.controller;

import com.rev.lms.identity.model.*;
import com.rev.lms.identity.repository.UserRepository;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RosterDirectoryControllerTest {
    @Test void resolvesOnlyIdsAuthorizedByEnrollment() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var status=new AtomicInteger(200);var empty=new AtomicBoolean(false);
        var token=new AtomicReference<String>();
        server.createContext("/api/v1/courses/2/roster-ids",exchange->{
            token.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] data="[31]".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(status.get(),empty.get()?-1:data.length);
            if(!empty.get())exchange.getResponseBody().write(data);exchange.close();
        });
        server.start();
        var repo=mock(UserRepository.class);
        var user=new User();ReflectionTestUtils.setField(user,"userId",31);
        user.setFirstName("Mira");user.setLastName("Clarke");user.setEmail("student@example.com");
        when(repo.findAllById(List.of(31))).thenReturn(List.of(user));
        var auth=new JwtAuthenticationToken(Jwt.withTokenValue("token").header("alg","RS256").subject("11").build());
        var controller=new RosterDirectoryController(repo,"http://127.0.0.1:"+server.getAddress().getPort());
        try {
            var result=controller.roster(auth,2);
            assertEquals(List.of(new RosterDirectoryController.Entry(31,"Mira Clarke","student@example.com")),result);
            assertEquals("Bearer token",token.get());verify(repo).findAllById(List.of(31));
            for(int code:List.of(401,403,404,500)){
                status.set(code);
                assertEquals(code==500?503:code,assertThrows(ResponseStatusException.class,()->controller.roster(auth,2)).getStatusCode().value());
            }
            status.set(200);empty.set(true);
            assertEquals(503,assertThrows(ResponseStatusException.class,()->controller.roster(auth,2)).getStatusCode().value());
            verifyNoMoreInteractions(repo);
        } finally {server.stop(0);}
        assertEquals(503,assertThrows(ResponseStatusException.class,()->controller.roster(auth,2)).getStatusCode().value());
    }
}
