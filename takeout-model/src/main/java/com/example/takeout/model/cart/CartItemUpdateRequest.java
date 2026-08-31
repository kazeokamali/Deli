package com.example.takeout.model.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CartItemUpdateRequest(
        @NotNull(message = "quantity must not be null")
        @Min(value = 1, message = "quantity must be at least 1")
        @Max(value = 99, message = "quantity must not exceed 99")
        Integer quantity,

        @NotNull(message = "selected flag must not be null")
        Boolean selected
) {
}
