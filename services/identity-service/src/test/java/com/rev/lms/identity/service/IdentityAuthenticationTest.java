package com.rev.lms.identity.service;

import com.rev.lms.identity.DTO.Request.*;
import com.rev.lms.identity.exception.*;
import com.rev.lms.identity.model.*;
import com.rev.lms.identity.repository.*;
import com.rev.lms.identity.controller.*;
import com.rev.lms.identity.DTO.Response.*;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpHeaders;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IdentityAuthenticationTest {
    private final UserRepository users=mock(UserRepository.class);
    private final RefreshTokenRepository tokens=mock(RefreshTokenRepository.class);
    private final PasswordEncoder passwords=mock(PasswordEncoder.class);
    @Test void registrationAllowsOnlyTeacherAndStudent() {
        var service=new UserService(users,passwords);
        when(users.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(passwords.encode("Password1!")).thenReturn("hash");
        for (Role role:new Role[]{Role.STUDENT,Role.TEACHER}) {
            assertEquals("a@example.com",service.createUser(new RegisterRequest(" A@EXAMPLE.COM ","Alice","User",role,"Password1!")).email());
        }
        assertThrows(IllegalArgumentException.class,()->service.createUser(new RegisterRequest("a@example.com","Alice","User",Role.ADMIN,"Password1!")));
        when(users.existsByEmail("a@example.com")).thenReturn(true);
        assertThrows(IllegalArgumentException.class,()->service.createUser(new RegisterRequest("a@example.com","Alice","User",Role.STUDENT,"Password1!")));
    }

    @Test void validatesEnumAndPasswordAndEmail() {
        try (var factory=jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            var validator=factory.getValidator();
            assertTrue(validator.validate(new RegisterRequest("a@example.com","Alice","User",Role.STUDENT,"Password1!")).isEmpty());
            assertFalse(validator.validate(new RegisterRequest("not-email","",null,null,"short")).isEmpty());
        }
    }

    @Test void refreshRejectsUnknownRevokedAndExpiredAndRotatesValidToken() {
        var service=new RefreshTokenService(tokens);
        var user=new User();
        assertNotNull(service.generateRefreshToken(user));
        assertThrows(InvalidCredentialsException.class,()->service.validateRefreshToken("bad"));
        assertEquals(401,new GlobalExceptionHandler().handleInvalidCredentials(new InvalidCredentialsException("expired")).getStatusCode().value());
        var token=new RefreshToken();
        token.setUser(user); token.setExpiresAt(LocalDateTime.now().plusDays(1)); token.setRevoked(true);
        when(tokens.findByTokenHash(any())).thenReturn(Optional.of(token));
        assertThrows(InvalidCredentialsException.class,()->service.validateRefreshToken("revoked"));
        token.setRevoked(false); token.setExpiresAt(LocalDateTime.now().minusDays(1));
        assertThrows(InvalidCredentialsException.class,()->service.validateRefreshToken("expired"));
        token.setExpiresAt(LocalDateTime.now().plusDays(1));
        assertSame(token,service.validateRefreshToken("valid"));
        assertNotNull(service.rotateRefreshToken("valid"));
        assertTrue(token.isRevoked());
        service.revokeRefreshToken(null); service.revokeRefreshToken(""); service.revokeRefreshToken("valid");
    }

    @Test void logoutInvalidatesSameCookiePathsAndPreservesTwoHourAccessToken() {
        var service=mock(AuthService.class);
        var response=new LoginResponse("a@example.com","access","refresh");
        when(service.login(any())).thenReturn(response);
        when(service.refresh("refresh")).thenReturn(response);
        var controller=new AuthController(service);
        var login=controller.login(new LoginRequest("a@example.com","password"));
        var cookies=login.getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE);
        assertTrue(cookies.stream().anyMatch(value -> value.contains("access_token=access") && value.contains("Max-Age=7200")));
        assertTrue(cookies.stream().anyMatch(value -> value.contains("refresh_token=refresh") && value.contains("Path=/api/auth;")));
        assertEquals(401,controller.refresh(null).getStatusCode().value());
        assertEquals(401,controller.refresh(" ").getStatusCode().value());
        assertEquals(200,controller.refresh("refresh").getStatusCode().value());
        assertTrue(controller.logout("refresh").getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE).stream()
            .anyMatch(value -> value.contains("Path=/api/auth/refresh") && value.contains("Max-Age=0")));
        verify(service).logout("refresh");
    }
}
