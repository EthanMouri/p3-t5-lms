package com.rev.lms.identity.DTO.Request;

import com.rev.lms.identity.model.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank @Email String email,
    @NotBlank String firstName,
    @NotBlank String lastName,
    @jakarta.validation.constraints.NotNull Role role,
    @NotBlank @Size(min = 8, max = 72) String password
) {}
