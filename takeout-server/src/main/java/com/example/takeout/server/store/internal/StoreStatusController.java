package com.example.takeout.server.store.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.store.StoreStatusResponse;
import com.example.takeout.server.store.StoreStatusService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/store/status")
public class StoreStatusController {
    private final StoreStatusService storeStatusService;

    public StoreStatusController(StoreStatusService storeStatusService) {
        this.storeStatusService = storeStatusService;
    }

    @GetMapping
    public ApiResponse<StoreStatusResponse> getStatus() {
        return ApiResponse.success(storeStatusService.getStatus());
    }
}
