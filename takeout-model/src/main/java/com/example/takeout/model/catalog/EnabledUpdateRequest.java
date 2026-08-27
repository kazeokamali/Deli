package com.example.takeout.model.catalog;

import jakarta.validation.constraints.NotNull;

public record EnabledUpdateRequest(
        @NotNull(message = "enabled must not be null")
        Boolean enabled
) {
}
