package com.rev.lms.identity.controller;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.rev.lms.identity.DTO.Request.LoginRequest;
import com.rev.lms.identity.DTO.Response.LoginResponse;
import com.rev.lms.identity.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    
    final private AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@RequestBody LoginRequest request) {
        LoginResponse result = authService.login(request);

        ResponseCookie accessCookie = ResponseCookie.from("access_token", result.accessToken())
            .httpOnly(true)
            .secure(false) // Local development only
            .path("/")
            .sameSite("Lax")
            .maxAge(Duration.ofMinutes(15))
            .build();

        ResponseCookie refreshCookie = ResponseCookie.from("refresh_token", result.refreshToken())
            .httpOnly(true)
            .secure(false) // Local development only
            .path("/api/auth/refresh")
            .sameSite("Lax")
            .maxAge(Duration.ofDays(7))
            .build();
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, accessCookie.toString())
            .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
            .body(result.email());
    }
}
