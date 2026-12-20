package com.rev.lms.identity.DTO.Request;
import jakarta.validation.constraints.NotBlank;
public record LoginRequest(@NotBlank String email, @NotBlank String password) {}
