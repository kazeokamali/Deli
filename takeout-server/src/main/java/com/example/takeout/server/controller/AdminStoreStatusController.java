package com.example.takeout.server.controller;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.store.StoreStatusResponse;
import com.example.takeout.model.store.StoreStatusUpdateRequest;
import com.example.takeout.server.config.OpenApiConfig;
import com.example.takeout.server.service.StoreStatusService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/store/status")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class AdminStoreStatusController {
    private final StoreStatusService storeStatusService;

    public AdminStoreStatusController(StoreStatusService storeStatusService) {
        this.storeStatusService = storeStatusService;
    }

    @GetMapping
    public ApiResponse<StoreStatusResponse> getStatus() {
        return ApiResponse.success(storeStatusService.getStatus());
    }

    @PutMapping
    public ApiResponse<StoreStatusResponse> update(
            @Valid @RequestBody StoreStatusUpdateRequest request
    ) {
        return ApiResponse.success(storeStatusService.update(request.status()));
    }
}
