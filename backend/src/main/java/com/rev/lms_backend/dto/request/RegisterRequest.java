package com.rev.lms_backend.dto.request;

import com.rev.lms_backend.enums.Roles;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank String firstName,
    @NotBlank String lastName,
    @NotBlank @Email String email,
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?.]).+$",
        message = "Password must contain an uppercase letter, lowercase letter, number, and special character"
    ) @NotBlank @Size(min = 8) String password,
    @NotNull(message = "Role is required")
    Roles role
) {}
