package com.rev.lms.identity.service;

import java.time.LocalDate;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.rev.lms.identity.DTO.Request.RegisterRequest;
import com.rev.lms.identity.DTO.Response.RegisterResponse;
import com.rev.lms.identity.repository.UserRepository;
import com.rev.lms.identity.model.AccountStatus;
import com.rev.lms.identity.model.Role;
import com.rev.lms.identity.model.User;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public RegisterResponse createUser(RegisterRequest request) {
        
        if(request.role() != Role.STUDENT && request.role() != Role.TEACHER) {
            throw new IllegalArgumentException("Invalid registration role.");
        }

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered.");
        }

        if (!request.password().equals(request.verifyPassword())) {
            throw new IllegalArgumentException("Passwords do not match.");
        }

        User user = new User();
        user.setEmail(email);
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setRole(request.role());
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setCreatedAt(LocalDate.now());
        user.setPassword(passwordEncoder.encode(request.password()));


        User savedUser = userRepository.save(user);

        return new RegisterResponse(savedUser.getEmail());
    } 
}
