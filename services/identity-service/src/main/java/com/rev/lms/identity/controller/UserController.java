package com.rev.lms.identity.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.rev.lms.identity.DTO.Request.RegisterRequest;
import com.rev.lms.identity.DTO.Response.RegisterResponse;
import com.rev.lms.identity.service.UserService;

@RestController
@RequestMapping("/api/auth")
public class UserController {
    
    final private UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> createUser(@jakarta.validation.Valid @RequestBody RegisterRequest request) {
        RegisterResponse result = userService.createUser(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }
}
