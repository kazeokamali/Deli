package com.example.takeout.model.auth;

public record LoginResponse(
        String accessToken,
        long expiresInSeconds,
        String username
) {
}

