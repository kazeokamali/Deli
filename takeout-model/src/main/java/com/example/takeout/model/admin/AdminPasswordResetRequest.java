package com.example.takeout.model.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminPasswordResetRequest(
        @NotBlank(message = "new password must not be blank")
        @Size(min = 6, max = 64, message = "password length must be between 6 and 64")
        String newPassword
) {
}
