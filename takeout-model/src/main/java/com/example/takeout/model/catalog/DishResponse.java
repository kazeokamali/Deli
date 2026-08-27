package com.example.takeout.model.catalog;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DishResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String name,
        BigDecimal price,
        String imageUrl,
        String description,
        Boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
