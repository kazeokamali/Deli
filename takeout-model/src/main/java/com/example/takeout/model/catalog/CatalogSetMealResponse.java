package com.example.takeout.model.catalog;

import java.math.BigDecimal;
import java.util.List;

public record CatalogSetMealResponse(
        Long id,
        Long categoryId,
        String name,
        BigDecimal price,
        String imageUrl,
        String description,
        List<SetMealDishItemResponse> dishes
) {
}
