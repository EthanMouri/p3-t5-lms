package com.rev.lms.identity.controller;

import com.rev.lms.identity.DTO.Request.RegisterRequest;
import com.rev.lms.identity.DTO.Response.RegisterResponse;
import com.rev.lms.identity.exception.GlobalExceptionHandler;
import com.rev.lms.identity.model.*;
import com.rev.lms.identity.repository.*;
import com.rev.lms.identity.service.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IdentityDirectoryTest {
    @Test void directoryAndProfileExposeNamesNotCredentials() {
        var users=mock(UserRepository.class);
        var user=new User();
        ReflectionTestUtils.setField(user,"userId",31);
        user.setFirstName("Alice");user.setLastName("Student");user.setRole(Role.STUDENT);
        user.setEmail("alice@example.com");user.setPassword("hash");
        user.setAccountStatus(AccountStatus.ACTIVE);user.setCreatedAt(LocalDate.of(2025,1,1));
        assertEquals(AccountStatus.ACTIVE,user.getAccountStatus());
        assertEquals(LocalDate.of(2025,1,1),user.getCreatedAt());
        when(users.findAllById(List.of(31))).thenReturn(List.of(user));
        when(users.findAll()).thenReturn(List.of(user));
        var controller=new UserDirectoryController(users);
        assertEquals(List.of(new UserDirectoryController.DirectoryEntry(31,"Alice","Student","STUDENT")),controller.displayNames(List.of(31)));
        assertEquals(controller.displayNames(List.of(31)),controller.directory());
        assertEquals(400,assertThrows(ResponseStatusException.class,()->controller.displayNames(Collections.nCopies(501,31))).getStatusCode().value());
        var auth=mock(AuthService.class);
        var jwt=mock(Jwt.class);when(jwt.getSubject()).thenReturn("31");
        when(auth.findById(31)).thenReturn(user);
        var profile=new AuthController(auth).getCurrentUser(jwt).getBody();
        assertEquals(31,profile.userId());assertEquals(user.getEmail(),profile.email());
        assertEquals("STUDENT",profile.role());assertEquals("Alice",profile.firstName());assertEquals("Student",profile.lastName());
    }

    @Test void registrationPersistsHashedCredentialsAndReturnsCreated() {
        var users=mock(UserRepository.class);var password=mock(PasswordEncoder.class);
        when(password.encode("Password123!")).thenReturn("hash");
        when(users.save(any(User.class))).thenAnswer(call->call.getArgument(0));
        var controller=new UserController(new UserService(users,password));
        var response=controller.createUser(new RegisterRequest("Alice@EXAMPLE.COM","Alice","Teacher",Role.TEACHER,"Password123!"));
        assertEquals(201,response.getStatusCode().value());assertEquals(new RegisterResponse("alice@example.com"),response.getBody());
        var captured=ArgumentCaptor.forClass(User.class);verify(users).save(captured.capture());
        assertEquals("hash",captured.getValue().getPassword());
        assertEquals(Role.TEACHER,captured.getValue().getRole());assertEquals(LocalDate.now(),captured.getValue().getCreatedAt());
        assertEquals(400,new GlobalExceptionHandler().handleIllegalArgument(new IllegalArgumentException("duplicate")).getStatusCode().value());
    }

    @Test void refreshStoresOnlyHashAndExpiresAfterSevenDays() {
        var repository=mock(RefreshTokenRepository.class);
        var service=new RefreshTokenService(repository);
        String raw=service.generateRefreshToken(new User());
        var captured=ArgumentCaptor.forClass(RefreshToken.class);verify(repository).save(captured.capture());
        var token=captured.getValue();
        assertNotEquals(raw,token.getTokenHash());
        assertNotNull(UUID.fromString(token.getRefreshTokenId()));
        assertEquals(7,Duration.between(token.getCreatedAt(),token.getExpiresAt()).toDays());
        assertFalse(token.isRevoked());
        service.revokeRefreshToken("unknown");
        verify(repository,times(1)).save(any());
    }
}
