package com.rev.lms_backend.service;

import org.springframework.stereotype.Service;

import com.rev.lms_backend.dto.response.UserResponse;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.UsersRepository;

@Service
public class UserService {

    private final UsersRepository usersRepository;

    public UserService(UsersRepository usersRepository) {
        this.usersRepository = usersRepository;
    }

    public UserResponse getUserByEmail(String email) {
        Users user = usersRepository.findByEmail(email)
            .orElseThrow(() -> new RuntimeException("User not found"));

        return new UserResponse(
            user.getUserId(),
            user.getEmail(),
            user.getFirstName(),
            user.getLastName(),
            user.getRoles()
        );
    }
}