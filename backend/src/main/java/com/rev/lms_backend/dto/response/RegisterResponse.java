package com.rev.lms_backend.dto.response;

public record RegisterResponse(
    Integer userId,
    String firstName,
    String lastName,
    String email,
    String role
) {}