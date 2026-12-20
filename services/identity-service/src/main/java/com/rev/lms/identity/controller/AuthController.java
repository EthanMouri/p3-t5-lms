package com.rev.lms.identity.controller;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.rev.lms.identity.DTO.Request.LoginRequest;
import com.rev.lms.identity.DTO.Response.LoginResponse;
import com.rev.lms.identity.DTO.Response.UserResponse;
import com.rev.lms.identity.model.User;
import com.rev.lms.identity.service.AuthService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    
    final private AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@jakarta.validation.Valid @RequestBody LoginRequest request) {
        LoginResponse result = authService.login(request);

        ResponseCookie accessCookie = ResponseCookie.from("access_token", result.accessToken())
            .httpOnly(true)
            .secure(false) // Local development only
            .path("/")
            .sameSite("Lax")
            .maxAge(Duration.ofMinutes(120))
            .build();

        ResponseCookie refreshCookie = ResponseCookie.from("refresh_token", result.refreshToken())
            .httpOnly(true)
            .secure(false) // Local development only
            .path("/api/auth")
            .sameSite("Lax")
            .maxAge(Duration.ofDays(7))
            .build();
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, accessCookie.toString())
            .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
            .header(HttpHeaders.SET_COOKIE, expiredLegacyRefreshCookie())
            .body(result.email());
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        Integer userId = Integer.valueOf(jwt.getSubject());

        User user = authService.findById(userId);

        UserResponse response = new UserResponse(
            user.getUserId(),
            user.getEmail(),
            user.getFirstName(),
            user.getLastName(),
            user.getRole().name()
        );

        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<Void> refresh(
            @CookieValue(name = "refresh_token", required = false) String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        LoginResponse result = authService.refresh(rawToken);

        ResponseCookie accessCookie = ResponseCookie.from("access_token", result.accessToken())
            .httpOnly(true)
            .secure(false) // Local development only
            .path("/")
            .sameSite("Lax")
            .maxAge(Duration.ofMinutes(120))
            .build();

        ResponseCookie refreshCookie = ResponseCookie.from("refresh_token", result.refreshToken())
            .httpOnly(true)
            .secure(false) // Local development only
            .path("/api/auth")
            .sameSite("Lax")
            .maxAge(Duration.ofDays(7))
            .build();

        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, accessCookie.toString())
            .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
            .header(HttpHeaders.SET_COOKIE, expiredLegacyRefreshCookie())
            .build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "refresh_token", required = false) String rawToken) {

        authService.logout(rawToken);

        ResponseCookie accessCookie = ResponseCookie.from("access_token", "")
            .httpOnly(true)
            .secure(false)
            .path("/")
            .sameSite("Lax")
            .maxAge(0)
            .build();

        ResponseCookie refreshCookie = ResponseCookie.from("refresh_token", "")
            .httpOnly(true)
            .secure(false)
            .path("/api/auth")
            .sameSite("Lax")
            .maxAge(0)
            .build();

        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, accessCookie.toString())
            .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
            .header(HttpHeaders.SET_COOKIE, expiredLegacyRefreshCookie())
            .build();
    }
    private String expiredLegacyRefreshCookie() {
        return ResponseCookie.from("refresh_token", "").httpOnly(true).secure(false)
                .path("/api/auth/refresh").sameSite("Lax").maxAge(0).build().toString();
    }
}
