package com.example.takeout.model.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserRegisterRequest(
        @NotBlank(message = "username must not be blank")
        @Pattern(
                regexp = "^[A-Za-z0-9_]{4,32}$",
                message = "username must contain 4 to 32 letters, numbers, or underscores"
        )
        String username,

        @NotBlank(message = "password must not be blank")
        @Size(min = 8, max = 72, message = "password length must be between 8 and 72")
        String password,

        @NotBlank(message = "display name must not be blank")
        @Size(max = 32, message = "display name length must be less than 32")
        String displayName
) {
}
