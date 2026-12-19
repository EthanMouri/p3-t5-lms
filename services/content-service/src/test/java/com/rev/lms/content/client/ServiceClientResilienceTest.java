package com.rev.lms.content.client;

import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class ServiceClientResilienceTest {
    private HttpServer server;
    private ExecutorService workers;
    private CircuitBreaker circuit;
    private AuthenticatedServiceClient client;
    private String baseUrl;
    private final AtomicInteger requests = new AtomicInteger();
    private final AtomicInteger responseStatus = new AtomicInteger(200);
    private final AtomicInteger failuresBeforeSuccess = new AtomicInteger();
    private final AtomicInteger delayMillis = new AtomicInteger();

    @BeforeEach void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        workers = Executors.newCachedThreadPool();
        server.setExecutor(workers);
        server.createContext("/course", exchange -> {
            requests.incrementAndGet();
            try {
                if (delayMillis.get() > 0) Thread.sleep(delayMillis.get());
                int status = failuresBeforeSuccess.getAndUpdate(value -> Math.max(0, value-1)) > 0
                        ? 503 : responseStatus.get();
                byte[] bytes = "{\"classId\":25}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                try (var body = exchange.getResponseBody()) { body.write(bytes); }
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
            } catch (IOException disconnected) {
                // The 2-second timeout test deliberately disconnects the requester.
            } finally {
                exchange.close();
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        circuit = AuthenticatedServiceClient.createCircuitBreaker("test-course");
        client = new AuthenticatedServiceClient(baseUrl,"test-course",circuit,
                AuthenticatedServiceClient.createRetry("test-course"));
    }

    @AfterEach void stop() {
        if (server != null) server.stop(0);
        if (workers != null) workers.shutdownNow();
    }

    private void expectStatus(HttpStatus expected) {
        var failure = assertThrows(ResponseStatusException.class, () -> client.get("/course","test-token"));
        assertEquals(expected,failure.getStatusCode());
    }

    @Test void configuredPolicyMatchesProjectThresholdAndBackoff() {
        var settings = circuit.getCircuitBreakerConfig();
        assertEquals(20, settings.getSlidingWindowSize());
        assertEquals(20, settings.getMinimumNumberOfCalls());
        assertEquals(50.0f, settings.getFailureRateThreshold());
        assertEquals(3, settings.getPermittedNumberOfCallsInHalfOpenState());
        assertEquals(10_000L, settings.getWaitIntervalFunctionInOpenState().apply(1).longValue());

        var retry = AuthenticatedServiceClient.createRetry("config-test").getRetryConfig();
        assertEquals(3, retry.getMaxAttempts());
        assertEquals(200L, retry.getIntervalFunction().apply(1).longValue());
        assertEquals(400L, retry.getIntervalFunction().apply(2).longValue());
    }

    @Test void retriesTransientFailuresAndReturnsRecoveredResponse() {
        failuresBeforeSuccess.set(2);
        assertEquals(25,client.get("/course","test-token").get("classId"));
        assertEquals(3,requests.get());
        assertEquals(2,circuit.getMetrics().getNumberOfFailedCalls());
        assertEquals(1,circuit.getMetrics().getNumberOfSuccessfulCalls());
    }

    @Test void doesNotRetryOrCountAuthenticationDenialsAndNotFound() {
        for (HttpStatus denied : new HttpStatus[]{HttpStatus.UNAUTHORIZED,HttpStatus.FORBIDDEN,HttpStatus.NOT_FOUND}) {
            responseStatus.set(denied.value());
            expectStatus(denied);
        }
        assertEquals(3,requests.get());
        assertEquals(0,circuit.getMetrics().getNumberOfBufferedCalls());
        assertEquals(CircuitBreaker.State.CLOSED,circuit.getState());
    }

    @Test void opensAtHalfOfTwentyCallsAndRecoversAfterThreeProbes() {
        for (int n=0;n<10;n++) client.get("/course","test-token");
        responseStatus.set(503);
        for (int n=0;n<3;n++) expectStatus(HttpStatus.SERVICE_UNAVAILABLE);
        assertEquals(19,requests.get());
        assertEquals(CircuitBreaker.State.CLOSED,circuit.getState());
        expectStatus(HttpStatus.SERVICE_UNAVAILABLE);
        assertEquals(20,requests.get());
        assertEquals(CircuitBreaker.State.OPEN,circuit.getState());

        expectStatus(HttpStatus.SERVICE_UNAVAILABLE);
        assertEquals(20,requests.get(),"Open circuit should not send another HTTP request.");

        // Deterministic state transition; the separate configuration test verifies the 10-second delay.
        responseStatus.set(200);
        circuit.transitionToHalfOpenState();
        for (int n=0;n<3;n++) client.get("/course","test-token");
        assertEquals(23,requests.get());
        assertEquals(CircuitBreaker.State.CLOSED,circuit.getState());
    }

    @Test void outageInOneClientDoesNotOpenAnotherClientsCircuit() {
        circuit.transitionToOpenState();
        expectStatus(HttpStatus.SERVICE_UNAVAILABLE);
        var other = new AuthenticatedServiceClient(baseUrl, "Independent dependency");
        assertEquals(25,other.get("/course","test-token").get("classId"));
        assertEquals(1,requests.get());
    }

    @Test void slowDependencyTimesOutRatherThanWaitingForItsResponse() {
        delayMillis.set(3500);
        assertTimeout(Duration.ofSeconds(12), () -> expectStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertEquals(3,requests.get());
        assertEquals(3,circuit.getMetrics().getNumberOfFailedCalls());
    }
}
