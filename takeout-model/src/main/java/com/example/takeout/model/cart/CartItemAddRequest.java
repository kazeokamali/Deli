package com.example.takeout.model.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CartItemAddRequest(
        @NotNull(message = "item type must not be null")
        CartItemType itemType,

        @NotNull(message = "item id must not be null")
        @Positive(message = "item id must be positive")
        Long itemId,

        @NotNull(message = "quantity must not be null")
        @Min(value = 1, message = "quantity must be at least 1")
        @Max(value = 99, message = "quantity must not exceed 99")
        Integer quantity
) {
}
