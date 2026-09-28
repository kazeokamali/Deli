package com.example.takeout.server.notification.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.notification.NotificationOutboxItemResponse;
import com.example.takeout.model.notification.NotificationOutboxStatsResponse;
import com.example.takeout.model.notification.NotificationOutboxStatus;
import com.example.takeout.server.shared.OpenApiConfig;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/notifications/outbox")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class NotificationOutboxAdminController {
    private final NotificationOutboxAdminService service;

    public NotificationOutboxAdminController(NotificationOutboxAdminService service) {
        this.service = service;
    }

    @GetMapping("/stats")
    public ApiResponse<NotificationOutboxStatsResponse> stats() {
        return ApiResponse.success(service.stats());
    }

    @GetMapping
    public ApiResponse<List<NotificationOutboxItemResponse>> findRecent(
            @RequestParam(defaultValue = "DEAD") NotificationOutboxStatus status,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit
    ) {
        return ApiResponse.success(service.findRecent(status, limit));
    }

    @PostMapping("/{id}/replay")
    public ApiResponse<Void> replay(@PathVariable long id) {
        service.replayDead(id);
        return ApiResponse.success();
    }
}
