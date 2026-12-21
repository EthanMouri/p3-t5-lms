package com.rev.lms.identity.service;
import com.rev.lms.identity.DTO.Request.LoginRequest;
import com.rev.lms.identity.model.*;
import com.rev.lms.identity.repository.UserRepository;
import com.rev.lms.identity.exception.InvalidCredentialsException;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AuthServiceTest {
    @Test void loginRefreshAndLogoutUseIdentityOwnedRecords() {
        var users=mock(UserRepository.class);
        var passwords=mock(PasswordEncoder.class);
        var jwt=mock(JwtService.class);
        var refresh=mock(RefreshTokenService.class);
        var service=new AuthService(users,passwords,jwt,refresh);
        var request=new LoginRequest("test@example.com","password");
        assertThrows(InvalidCredentialsException.class,()->service.login(request));
        var user=new User(); user.setEmail("test@example.com");user.setPassword("hash");
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        assertThrows(InvalidCredentialsException.class,()->service.login(request));
        when(passwords.matches("password","hash")).thenReturn(true);
        when(jwt.generateAccessToken(user)).thenReturn("access");
        when(refresh.generateRefreshToken(user)).thenReturn("refresh");
        assertEquals("access",service.login(request).accessToken());
        assertThrows(jakarta.persistence.EntityNotFoundException.class,()->service.findById(31));
        when(users.findById(31)).thenReturn(Optional.of(user));
        assertSame(user,service.findById(31));
        var token=new RefreshToken();token.setUser(user);
        when(refresh.validateRefreshToken("refresh")).thenReturn(token);
        when(refresh.rotateRefreshToken("refresh")).thenReturn("rotated");
        assertEquals("rotated",service.refresh("refresh").refreshToken());
        service.logout("rotated");verify(refresh).revokeRefreshToken("rotated");
    }
}
