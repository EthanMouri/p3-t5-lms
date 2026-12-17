package com.rev.lms_backend.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.UsersRepository;
import com.rev.lms_backend.security.JwtService;
import com.rev.lms_backend.dto.request.LoginRequest;
import com.rev.lms_backend.dto.request.RegisterRequest;
import com.rev.lms_backend.dto.response.RegisterResponse;
import com.rev.lms_backend.enums.Roles;

@Service 
public class AuthService {
        private final PasswordEncoder passwordEncoder;
        private final UsersRepository usersRepository;
        private final JwtService jwtService;

    public AuthService(PasswordEncoder passwordEncoder, UsersRepository usersRepository, JwtService jwtService) {
        this.passwordEncoder = passwordEncoder;
        this.usersRepository = usersRepository;
        this.jwtService = jwtService;
    }

    public RegisterResponse register(RegisterRequest request) {
        if (request.role() == Roles.ADMIN) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Administrator accounts can only be created by an administrator."
            );
        }

        Users user = new Users();
        String hashedPassword = passwordEncoder.encode(request.password());

        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setEmail(request.email());
        user.setRoles(request.role());
        user.setPassword(hashedPassword);

        Users savedUser = usersRepository.save(user);

        return new RegisterResponse(
            savedUser.getUserId(),
            savedUser.getFirstName(),
            savedUser.getLastName(),
            savedUser.getEmail(),
            savedUser.getRoles().name()
        );
    }
    
    public String login(LoginRequest request) {
        Users user = usersRepository.findByEmail(request.email())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password."
            ));

        if (!passwordEncoder.matches(
            request.password(),
            user.getPassword()
        )) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password."
            );
        }

        return jwtService.generateToken(user);
    }
}
