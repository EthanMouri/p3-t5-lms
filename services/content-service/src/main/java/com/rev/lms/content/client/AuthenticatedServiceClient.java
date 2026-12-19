package com.rev.lms.content.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Read-only requests to the services that own course and enrollment data.
 * Never forwards cookies, request-supplied user IDs or unvalidated identity headers.
 */
final class AuthenticatedServiceClient {
    private final RestClient client;
    private final String serviceName;

    AuthenticatedServiceClient(String baseUrl, String serviceName) {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(2));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.serviceName = serviceName;
    }

    Map<?, ?> get(String path, String token, Object... variables) {
        return getTyped(path, token, new ParameterizedTypeReference<Map<String, Object>>() {}, variables);
    }

    <T> T getTyped(String path, String token, ParameterizedTypeReference<T> responseType, Object... variables) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to continue.");
        }
        try {
            T response = client.get().uri(path, variables)
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve()
                    .onStatus(status -> status.is3xxRedirection(), (request, redirect) -> {
                        throw unavailable();
                    })
                    .body(responseType);
            if (response == null) throw unavailable();
            return response;
        } catch (RestClientResponseException error) {
            int status = error.getStatusCode().value();
            if (status == 401) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in again.");
            }
            if (status == 403) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access.");
            }
            if (status == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The requested record was not found.");
            }
            // Never reveal downstream response bodies, URLs, or tokens to clients.
            throw unavailable();
        } catch (RestClientException error) {
            throw unavailable();
        }
    }

    int positiveInteger(Map<?, ?> data, String key) {
        Object value = data.get(key);
        // Require an actual integer, not a string, boolean or decimal.
        if (value instanceof Integer integer && integer > 0) return integer;
        if (value instanceof Long number && number > 0 && number <= Integer.MAX_VALUE) {
            return number.intValue();
        }
        throw unavailable();
    }

    String text(Map<?, ?> data, String key) {
        Object value = data.get(key);
        if (value instanceof String text && !text.isBlank()) return text;
        throw unavailable();
    }

    ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                serviceName + " could not verify the requested information. Try again shortly.");
    }
}
