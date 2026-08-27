package com.example.takeout.model.catalog;

import java.math.BigDecimal;

public record CatalogDishResponse(
        Long id,
        Long categoryId,
        String name,
        BigDecimal price,
        String imageUrl,
        String description
) {
}
