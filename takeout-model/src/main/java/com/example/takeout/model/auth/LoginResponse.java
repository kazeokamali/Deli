package com.example.takeout.model.auth;

import com.example.takeout.model.admin.AdminRole;

public record LoginResponse(
        String accessToken,
        long expiresInSeconds,
        String username,
        String displayName,
        AdminRole role
) {
}
