package com.example.takeout.model.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminUserCreateRequest(
        @NotBlank(message = "username must not be blank")
        @Pattern(
                regexp = "^[A-Za-z0-9_]{3,32}$",
                message = "username must contain 3-32 letters, numbers, or underscores"
        )
        String username,

        @NotBlank(message = "password must not be blank")
        @Size(min = 6, max = 64, message = "password length must be between 6 and 64")
        String password,

        @NotBlank(message = "display name must not be blank")
        @Size(max = 32, message = "display name length must be less than 32")
        String displayName,

        @NotNull(message = "role must not be null")
        AdminRole role
) {
}
