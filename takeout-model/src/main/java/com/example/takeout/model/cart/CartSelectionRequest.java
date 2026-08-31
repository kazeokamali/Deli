package com.example.takeout.model.cart;

import jakarta.validation.constraints.NotNull;

public record CartSelectionRequest(
        @NotNull(message = "selected flag must not be null")
        Boolean selected
) {
}
