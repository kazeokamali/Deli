package com.example.takeout.model.catalog;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SetMealDishItemRequest(
        @NotNull(message = "dish id must not be null")
        @Positive(message = "dish id must be positive")
        Long dishId,

        @NotNull(message = "dish quantity must not be null")
        @Positive(message = "dish quantity must be positive")
        Integer quantity
) {
}
