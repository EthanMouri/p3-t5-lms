package com.rev.lms_backend.dto.response;

import com.rev.lms_backend.enums.Roles;

public record UserResponse(
    Integer userId,
    String email,
    String firstName,
    String lastName,
    Roles role
) {}