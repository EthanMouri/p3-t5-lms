package com.rev.lms.identity.DTO.Response;

public record UserResponse(
    Integer userId,
    String email,
    String firstName,
    String lastName,
    String role
) {}
