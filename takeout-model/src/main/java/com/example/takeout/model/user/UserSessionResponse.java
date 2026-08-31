package com.example.takeout.model.user;

public record UserSessionResponse(
        String accessToken,
        long expiresInSeconds,
        Long userId,
        String username,
        String displayName,
        String role
) {
}
