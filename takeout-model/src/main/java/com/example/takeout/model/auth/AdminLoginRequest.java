package com.example.takeout.model.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminLoginRequest(
        @NotBlank(message = "username must not be blank")
        @Size(max = 32, message = "username length must be less than 32")
        String username,

        @NotBlank(message = "password must not be blank")
        @Size(min = 6, max = 64, message = "password length must be between 6 and 64")
        String password
) {
}

