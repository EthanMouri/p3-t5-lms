package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rev.lms_backend.dto.request.LoginRequest;
import com.rev.lms_backend.dto.request.RegisterRequest;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.UsersRepository;
import com.rev.lms_backend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

class AuthServiceTest {

    @Test
    void publicRegistrationCannotCreateAdministratorAccounts() {
        UsersRepository usersRepository = mock(UsersRepository.class);
        AuthService authService = new AuthService(
                mock(PasswordEncoder.class),
                usersRepository,
                mock(JwtService.class));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(new RegisterRequest(
                        "Avery",
                        "Admin",
                        "admin@example.com",
                        "Passw0rd!",
                        Roles.ADMIN)));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(usersRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void loginGeneratesTokenForAValidPassword() {
        UsersRepository usersRepository = mock(UsersRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        JwtService jwtService = mock(JwtService.class);
        AuthService authService = new AuthService(passwordEncoder, usersRepository, jwtService);
        Users user = new Users();
        user.setPassword("stored-hash");
        LoginRequest request = new LoginRequest("student@example.com", "password");
        when(usersRepository.findByEmail(request.email())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(request.password(), user.getPassword())).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("signed-token");

        assertEquals("signed-token", authService.login(request));
    }

    @Test
    void loginRejectsUnknownEmailAndIncorrectPassword() {
        UsersRepository usersRepository = mock(UsersRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AuthService authService = new AuthService(
                passwordEncoder, usersRepository, mock(JwtService.class));
        LoginRequest request = new LoginRequest("student@example.com", "wrong-password");
        when(usersRepository.findByEmail(request.email())).thenReturn(Optional.empty());

        ResponseStatusException missingUser = assertThrows(
                ResponseStatusException.class, () -> authService.login(request));
        assertEquals(HttpStatus.UNAUTHORIZED, missingUser.getStatusCode());

        Users user = new Users();
        user.setPassword("stored-hash");
        when(usersRepository.findByEmail(request.email())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(request.password(), user.getPassword())).thenReturn(false);
        ResponseStatusException badPassword = assertThrows(
                ResponseStatusException.class, () -> authService.login(request));
        assertEquals(HttpStatus.UNAUTHORIZED, badPassword.getStatusCode());
    }
}
