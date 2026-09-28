package com.example.takeout.server.catalog.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.catalog.CategoryCreateRequest;
import com.example.takeout.model.catalog.CategoryResponse;
import com.example.takeout.model.catalog.CategoryType;
import com.example.takeout.model.catalog.CategoryUpdateRequest;
import com.example.takeout.model.catalog.EnabledUpdateRequest;
import com.example.takeout.server.shared.OpenApiConfig;
import com.example.takeout.server.catalog.internal.CategoryService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/categories")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class AdminCategoryController {
    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ApiResponse<List<CategoryResponse>> findAll(
            @RequestParam(required = false) CategoryType type,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) String name
    ) {
        return ApiResponse.success(categoryService.findAll(type, enabled, name));
    }

    @GetMapping("/{id}")
    public ApiResponse<CategoryResponse> findById(@PathVariable long id) {
        return ApiResponse.success(categoryService.findById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CategoryResponse> create(
            @Valid @RequestBody CategoryCreateRequest request
    ) {
        return ApiResponse.success(categoryService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<CategoryResponse> update(
            @PathVariable long id,
            @Valid @RequestBody CategoryUpdateRequest request
    ) {
        return ApiResponse.success(categoryService.update(id, request));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<CategoryResponse> changeStatus(
            @PathVariable long id,
            @Valid @RequestBody EnabledUpdateRequest request
    ) {
        return ApiResponse.success(categoryService.changeStatus(id, request.enabled()));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        categoryService.delete(id);
        return ApiResponse.success();
    }
}
