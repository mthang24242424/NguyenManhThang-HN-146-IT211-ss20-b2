package com.example.bai2.dto;

public record AuthResponse(
        String accessToken,
        String refreshToken
) {
}
