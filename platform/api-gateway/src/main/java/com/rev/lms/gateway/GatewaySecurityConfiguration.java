package com.rev.lms.gateway;

import com.rev.lms.authentication.AuthenticationPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import reactor.core.publisher.Mono;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
public class GatewaySecurityConfiguration {
    @Bean
    SecurityWebFilterChain gatewaySecurityFilterChain(ServerHttpSecurity http) {
        ServerBearerTokenAuthenticationConverter headerConverter = new ServerBearerTokenAuthenticationConverter();
        return http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
            .csrf(csrf -> csrf.disable())
            .addFilterBefore((exchange, chain) -> {
                var request = exchange.getRequest();
                if (AuthenticationPolicy.rejectedBrowserOrigin(request.getMethod().name(),
                        request.getPath().value(),
                        request.getCookies().containsKey(AuthenticationPolicy.ACCESS_COOKIE),
                        request.getHeaders().getFirst("Origin"), request.getHeaders().getFirst("Referer"))) {
                    exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                    return exchange.getResponse().setComplete();
                }
                return chain.filter(exchange);
            }, SecurityWebFiltersOrder.AUTHENTICATION)
            .authorizeExchange(auth -> auth
                .pathMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**",
                    "/actuator/prometheus", "/actuator/gateway/routes",
                    "/development/health/**", "/.well-known/jwks.json", "/api/courses").permitAll()
                .pathMatchers(HttpMethod.POST, AuthenticationPolicy.PUBLIC_AUTH_POSTS).permitAll()
                .pathMatchers("/api/admin/**", "/api/v1/admin/**", "/development/authentication/*/admin").hasRole("ADMIN")
                .pathMatchers(HttpMethod.POST, "/api/v1/courses/*/enrollments", "/api/v1/courses/*/enrolments", "/api/v1/enrollments/*",
                    "/api/v1/assessments/*/attempts", "/api/v1/assessments/*/attempts/*/submit").hasAnyRole("STUDENT","LEARNER")
                .pathMatchers(HttpMethod.PUT, "/api/v1/assessments/*/attempts/*/answers").hasAnyRole("STUDENT","LEARNER")
                .pathMatchers(HttpMethod.POST, "/api/v1/courses/*/assessments", "/api/v1/assessments/courses/*/modules/*", "/api/v1/assessments/*/questions/ai-draft").hasAnyRole("ADMIN","TEACHER","TRAINER")
                .anyExchange().authenticated())
            .oauth2ResourceServer(resource -> resource
                .bearerTokenConverter(exchange -> {
                    var request = exchange.getRequest();
                    if (AuthenticationPolicy.publicAuthenticationPost(request.getMethod().name(),
                            request.getPath().value())) return Mono.empty();
                    return headerConverter.convert(exchange).switchIfEmpty(Mono.defer(() -> {
                        HttpCookie cookie = request.getCookies().getFirst(AuthenticationPolicy.ACCESS_COOKIE);
                        return cookie == null || cookie.getValue().isBlank()
                            ? Mono.empty() : Mono.just(new BearerTokenAuthenticationToken(cookie.getValue()));
                    }));
                })
                .jwt(jwt -> jwt.jwtAuthenticationConverter(
                    new ReactiveJwtAuthenticationConverterAdapter(AuthenticationPolicy.jwtConverter()))))
            .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(List.of(
            "http://localhost:5173",
            "http://127.0.0.1:5173",
            "http://localhost:5174",
            "http://127.0.0.1:5174"
        ));
        configuration.setAllowedMethods(
            List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        );
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
            new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}
