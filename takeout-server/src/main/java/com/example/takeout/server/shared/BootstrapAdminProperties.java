package com.example.takeout.server.shared;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.bootstrap-admin")
public record BootstrapAdminProperties(
        String username,
        String password,
        String displayName
) {
    public BootstrapAdminProperties {
        username = username == null ? null : username.trim();
        displayName = displayName == null ? null : displayName.trim();

        if (username == null || !username.matches("^[A-Za-z0-9_]{3,32}$")) {
            throw new IllegalArgumentException(
                    "app.bootstrap-admin.username must contain 3-32 letters, numbers, or underscores"
            );
        }
        if (password == null || password.isBlank() || password.length() < 6
                || password.length() > 64) {
            throw new IllegalArgumentException(
                    "app.bootstrap-admin.password length must be between 6 and 64"
            );
        }
        if (displayName == null || displayName.isBlank() || displayName.length() > 32) {
            throw new IllegalArgumentException(
                    "app.bootstrap-admin.display-name must contain 1-32 characters"
            );
        }
    }
}
