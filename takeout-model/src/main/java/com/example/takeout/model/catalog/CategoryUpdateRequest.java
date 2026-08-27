package com.example.takeout.model.catalog;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryUpdateRequest(
        @NotBlank(message = "category name must not be blank")
        @Size(max = 64, message = "category name length must be less than 64")
        String name,

        @NotNull(message = "category type must not be null")
        CategoryType type,

        @NotNull(message = "sort order must not be null")
        @Min(value = 0, message = "sort order must not be negative")
        Integer sortOrder,

        @NotNull(message = "enabled must not be null")
        Boolean enabled
) {
}
