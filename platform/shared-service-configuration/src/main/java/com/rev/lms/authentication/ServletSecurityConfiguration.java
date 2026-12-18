package com.rev.lms.authentication;

import java.io.IOException;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableMethodSecurity
public class ServletSecurityConfiguration {
    @Bean
    SecurityFilterChain serviceSecurityFilterChain(HttpSecurity http, @Value("${spring.application.name}") String serviceName) throws Exception {
        DefaultBearerTokenResolver headerResolver = new DefaultBearerTokenResolver();
        return http
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // The origin guard below protects cookie-authenticated writes and auth POSTs.
            .csrf(csrf -> csrf.disable())
            .addFilterBefore(new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                                 FilterChain chain) throws ServletException, IOException {
                    if (AuthenticationPolicy.rejectedBrowserOrigin(request.getMethod(), request.getRequestURI(),
                            accessCookie(request) != null, request.getHeader("Origin"), request.getHeader("Referer"))) {
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        return;
                    }
                    chain.doFilter(request, response);
                }
            }, BearerTokenAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> {
                auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                    .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**",
                        "/actuator/prometheus").permitAll();
                if ("identity-service".equals(serviceName)) {
                    auth.requestMatchers(HttpMethod.GET, "/.well-known/jwks.json").permitAll()
                        .requestMatchers(HttpMethod.POST, AuthenticationPolicy.PUBLIC_AUTH_POSTS).permitAll();
                }
                if ("course-service".equals(serviceName)) {
                    auth.requestMatchers(HttpMethod.GET, "/api/courses").permitAll();
                }
                auth.requestMatchers("/api/admin/**", "/api/v1/admin/**",
                        "/development/authentication/admin").hasRole("ADMIN")
                    .anyRequest().authenticated();
            })
            .oauth2ResourceServer(resource -> resource
                .bearerTokenResolver(request -> {
                    if (AuthenticationPolicy.publicAuthenticationPost(request.getMethod(), request.getRequestURI())) {
                        return null;
                    }
                    String bearer = headerResolver.resolve(request);
                    return bearer != null ? bearer : accessCookie(request);
                })
                .jwt(jwt -> jwt.jwtAuthenticationConverter(AuthenticationPolicy.jwtConverter())))
            .build();
    }

    private static String accessCookie(HttpServletRequest request) {
        if (request.getCookies() == null) return null;
        for (Cookie cookie : request.getCookies()) {
            if (AuthenticationPolicy.ACCESS_COOKIE.equals(cookie.getName()) && !cookie.getValue().isBlank()) return cookie.getValue();
        }
        return null;
    }
}
