package com.example.takeout.server.catalog.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.catalog.CategoryType;
import com.example.takeout.model.catalog.CatalogCategoryResponse;
import com.example.takeout.model.catalog.CatalogDishResponse;
import com.example.takeout.model.catalog.CatalogSetMealResponse;
import com.example.takeout.server.catalog.internal.CategoryService;
import com.example.takeout.server.catalog.internal.DishService;
import com.example.takeout.server.catalog.internal.SetMealService;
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
    private final SetMealService setMealService;

    public CatalogController(
            CategoryService categoryService,
            DishService dishService,
            SetMealService setMealService
    ) {
        this.categoryService = categoryService;
        this.dishService = dishService;
        this.setMealService = setMealService;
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

    @GetMapping("/set-meals")
    public ApiResponse<List<CatalogSetMealResponse>> findSetMeals(
            @RequestParam @Positive long categoryId
    ) {
        return ApiResponse.success(setMealService.findPublic(categoryId));
    }
}
