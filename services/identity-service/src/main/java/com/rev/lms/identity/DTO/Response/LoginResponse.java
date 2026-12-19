package com.rev.lms.identity.DTO.Response;

public record LoginResponse(String email, String accessToken, String refreshToken) {}
