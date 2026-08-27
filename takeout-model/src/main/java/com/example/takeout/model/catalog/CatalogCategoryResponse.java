package com.example.takeout.model.catalog;

public record CatalogCategoryResponse(
        Long id,
        String name,
        CategoryType type,
        Integer sortOrder
) {
}
