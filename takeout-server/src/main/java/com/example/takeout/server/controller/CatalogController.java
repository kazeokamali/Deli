package com.example.takeout.server.controller;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.catalog.CategoryType;
import com.example.takeout.model.catalog.CatalogCategoryResponse;
import com.example.takeout.model.catalog.CatalogDishResponse;
import com.example.takeout.server.service.CategoryService;
import com.example.takeout.server.service.DishService;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/catalog")
public class CatalogController {
    private final CategoryService categoryService;
    private final DishService dishService;

    public CatalogController(CategoryService categoryService, DishService dishService) {
        this.categoryService = categoryService;
        this.dishService = dishService;
    }

    @GetMapping("/categories")
    public ApiResponse<List<CatalogCategoryResponse>> findCategories(
            @RequestParam(required = false) CategoryType type
    ) {
        return ApiResponse.success(categoryService.findPublic(type));
    }

    @GetMapping("/dishes")
    public ApiResponse<List<CatalogDishResponse>> findDishes(
            @RequestParam @Positive long categoryId
    ) {
        return ApiResponse.success(dishService.findPublic(categoryId));
    }
}
