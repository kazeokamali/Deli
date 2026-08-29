package com.example.takeout.model.catalog;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SetMealResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String name,
        BigDecimal price,
        String imageUrl,
        String description,
        Boolean enabled,
        List<SetMealDishItemResponse> dishes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
