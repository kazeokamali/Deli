package com.example.takeout.model.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminUserUpdateRequest(
        @NotBlank(message = "display name must not be blank")
        @Size(max = 32, message = "display name length must be less than 32")
        String displayName,

        @NotNull(message = "role must not be null")
        AdminRole role,

        @NotNull(message = "enabled must not be null")
        Boolean enabled
) {
}
