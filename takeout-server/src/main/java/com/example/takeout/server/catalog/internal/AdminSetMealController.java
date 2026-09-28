package com.example.takeout.server.catalog.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.common.PageResponse;
import com.example.takeout.model.catalog.EnabledUpdateRequest;
import com.example.takeout.model.catalog.SetMealCreateRequest;
import com.example.takeout.model.catalog.SetMealResponse;
import com.example.takeout.model.catalog.SetMealUpdateRequest;
import com.example.takeout.server.shared.OpenApiConfig;
import com.example.takeout.server.catalog.internal.SetMealService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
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

@Validated
@RestController
@RequestMapping("/api/admin/set-meals")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class AdminSetMealController {
    private final SetMealService setMealService;

    public AdminSetMealController(SetMealService setMealService) {
        this.setMealService = setMealService;
    }

    @GetMapping
    public ApiResponse<PageResponse<SetMealResponse>> findPage(
            @RequestParam(defaultValue = "1") @Min(1) long page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Boolean enabled
    ) {
        return ApiResponse.success(setMealService.findPage(page, size, categoryId, name, enabled));
    }

    @GetMapping("/{id}")
    public ApiResponse<SetMealResponse> findById(@PathVariable long id) {
        return ApiResponse.success(setMealService.findById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SetMealResponse> create(
            @Valid @RequestBody SetMealCreateRequest request
    ) {
        return ApiResponse.success(setMealService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<SetMealResponse> update(
            @PathVariable long id,
            @Valid @RequestBody SetMealUpdateRequest request
    ) {
        return ApiResponse.success(setMealService.update(id, request));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<SetMealResponse> changeStatus(
            @PathVariable long id,
            @Valid @RequestBody EnabledUpdateRequest request
    ) {
        return ApiResponse.success(setMealService.changeStatus(id, request.enabled()));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        setMealService.delete(id);
        return ApiResponse.success();
    }
}
