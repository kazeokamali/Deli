package com.example.takeout.model.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record SetMealUpdateRequest(
        @NotNull(message = "category id must not be null")
        @Positive(message = "category id must be positive")
        Long categoryId,

        @NotBlank(message = "set meal name must not be blank")
        @Size(max = 64, message = "set meal name length must be less than 64")
        String name,

        @NotNull(message = "price must not be null")
        @DecimalMin(value = "0.01", message = "price must be greater than zero")
        @Digits(integer = 8, fraction = 2, message = "price supports up to 8 integers and 2 decimals")
        BigDecimal price,

        @Size(max = 512, message = "image URL length must be less than 512")
        String imageUrl,

        @Size(max = 512, message = "description length must be less than 512")
        String description,

        @NotNull(message = "enabled must not be null")
        Boolean enabled,

        @NotEmpty(message = "set meal must contain at least one dish")
        List<@Valid SetMealDishItemRequest> dishes
) {
}
