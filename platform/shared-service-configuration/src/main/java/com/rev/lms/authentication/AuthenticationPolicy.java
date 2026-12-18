package com.rev.lms.authentication;

import java.net.URI;
import java.util.Set;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

public final class AuthenticationPolicy {
    private AuthenticationPolicy() {}

    public static final String ACCESS_COOKIE = "access_token";
    public static final String[] PUBLIC_AUTH_POSTS = {
        "/api/auth/register", "/api/auth/login", "/api/auth/logout", "/api/auth/refresh",
        "/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/logout", "/api/v1/auth/refresh"
    };
    private static final Set<String> TRUSTED_ORIGINS = Set.of(
        "http://localhost:5173", "http://127.0.0.1:5173",
        "http://localhost:8080", "http://127.0.0.1:8080"
    );

    public static JwtAuthenticationConverter jwtConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        // Existing service methods use Principal.getName() to look up the user's email.
        converter.setPrincipalClaimName("email");
        return converter;
    }

    public static boolean publicAuthenticationPost(String method, String path) {
        return "POST".equals(method) && Set.of(PUBLIC_AUTH_POSTS).contains(path);
    }

    // Local HTTP cookie authentication needs CSRF protection. Check an exact
    // trusted browser origin on unsafe requests rather than disabling protection.
    public static boolean rejectedBrowserOrigin(String method, String path,
                                                boolean hasCookie, String origin, String referer) {
        if (Set.of("GET", "HEAD", "OPTIONS").contains(method)) return false;
        if (!hasCookie && !publicAuthenticationPost(method, path)
                && origin == null && referer == null) return false;
        if (origin != null) return !TRUSTED_ORIGINS.contains(origin);
        if (referer == null) return true;
        try {
            URI source = URI.create(referer);
            if (source.getHost() == null || source.getUserInfo() != null) return true;
            String candidate = source.getScheme() + "://" + source.getHost()
                + (source.getPort() == -1 ? "" : ":" + source.getPort());
            return !TRUSTED_ORIGINS.contains(candidate);
        } catch (IllegalArgumentException exception) {
            return true;
        }
    }
}
