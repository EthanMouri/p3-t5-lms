package com.rev.lms.identity.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rev.lms.identity.DTO.Request.LoginRequest;
import com.rev.lms.identity.DTO.Response.LoginResponse;
import com.rev.lms.identity.exception.InvalidCredentialsException;
import com.rev.lms.identity.model.RefreshToken;
import com.rev.lms.identity.model.User;
import com.rev.lms.identity.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;

@Service
public class AuthService {
    
    final private UserRepository userRepository;
    final private PasswordEncoder passwordEncoder;
    final private JwtService jwtService;
    final private RefreshTokenService refreshService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService, RefreshTokenService refreshService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshService = refreshService;
    }
    @Transactional
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
            .orElseThrow(() -> new InvalidCredentialsException("Email or password incorrect"));

        if(!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidCredentialsException("Email or password incorrect");
        }

        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = refreshService.generateRefreshToken(user);

        return new LoginResponse(user.getEmail(), accessToken, refreshToken);
    }

    public User findById(Integer userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new EntityNotFoundException("User not found"));
    }

    @Transactional
    public LoginResponse refresh(String rawToken) {

        RefreshToken oldToken = refreshService.validateRefreshToken(rawToken);
        User user = oldToken.getUser();

        String newRefreshToken = refreshService.rotateRefreshToken(rawToken);
        String newAccessToken = jwtService.generateAccessToken(user);

        return new LoginResponse(
            user.getEmail(),
            newAccessToken,
            newRefreshToken
        );
    }

    @Transactional
    public void logout(String rawToken) {
        refreshService.revokeRefreshToken(rawToken);
    }
}
