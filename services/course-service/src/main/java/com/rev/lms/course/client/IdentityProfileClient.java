package com.rev.lms.course.client;

import com.rev.lms.course.security.CourseActor;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class IdentityProfileClient {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Profile(Integer userId, String firstName, String lastName) {}
    private final RestClient client;
    private final io.github.resilience4j.circuitbreaker.CircuitBreaker breaker =
        io.github.resilience4j.circuitbreaker.CircuitBreaker.of("course-identity",
            io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.custom()
                .slidingWindowSize(20).minimumNumberOfCalls(10).failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10)).build());
    private final io.github.resilience4j.retry.Retry retry = io.github.resilience4j.retry.Retry.of("course-identity",
            io.github.resilience4j.retry.RetryConfig.custom().maxAttempts(2).waitDuration(Duration.ofMillis(200))
                .retryExceptions(org.springframework.web.client.ResourceAccessException.class,
                    org.springframework.web.client.HttpServerErrorException.class).build());

    public IdentityProfileClient(@Value("${lms.course.identity-url:http://127.0.0.1:8081}") String identityUrl) {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(2));
        this.client = RestClient.builder().baseUrl(identityUrl).requestFactory(factory).build();
    }

    /** Identity currently exposes only the authenticated user's profile, not a public instructor directory. */
    public Optional<String> ownName(CourseActor actor) {
        try {
            var profile = retry.executeSupplier(() -> breaker.executeSupplier(() -> client.get().uri("/api/auth/me").headers(h -> h.setBearerAuth(actor.bearer()))
                    .retrieve().body(Profile.class)));
            if (profile != null && Integer.valueOf(actor.userId()).equals(profile.userId())
                    && profile.firstName() != null && profile.lastName() != null) {
                String name = (profile.firstName() + " " + profile.lastName()).strip();
                if (!name.isEmpty()) return Optional.of(name);
            }
        } catch (RestClientException | io.github.resilience4j.circuitbreaker.CallNotPermittedException unavailable) {
            // A display label must not make the catalogue or course creation unavailable.
        }
        return Optional.empty();
    }
}
