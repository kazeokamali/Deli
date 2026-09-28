package com.example.takeout.server.ordering.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.common.PageResponse;
import com.example.takeout.model.order.OrderReasonRequest;
import com.example.takeout.model.order.OrderResponse;
import com.example.takeout.model.order.OrderStatus;
import com.example.takeout.model.order.OrderSummaryResponse;
import com.example.takeout.server.shared.OpenApiConfig;
import com.example.takeout.server.ordering.internal.OrderService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class AdminOrderController {
    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ApiResponse<PageResponse<OrderSummaryResponse>> findPage(
            @RequestParam(defaultValue = "1") @Min(1) long page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) @Size(max = 32) String orderNumber,
            @RequestParam(required = false) @Positive Long userId
    ) {
        return ApiResponse.success(orderService.findAdminPage(
                page,
                size,
                status,
                orderNumber,
                userId
        ));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderResponse> findById(@PathVariable long id) {
        return ApiResponse.success(orderService.findAdminById(id));
    }

    @PostMapping("/{id}/accept")
    public ApiResponse<OrderResponse> accept(@PathVariable long id) {
        return ApiResponse.success(orderService.accept(id));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<OrderResponse> reject(
            @PathVariable long id,
            @Valid @RequestBody OrderReasonRequest request
    ) {
        return ApiResponse.success(orderService.reject(id, request));
    }

    @PostMapping("/{id}/ready")
    public ApiResponse<OrderResponse> markReady(@PathVariable long id) {
        return ApiResponse.success(orderService.markReady(id));
    }

    @PostMapping("/{id}/dispatch")
    public ApiResponse<OrderResponse> dispatch(@PathVariable long id) {
        return ApiResponse.success(orderService.dispatch(id));
    }

    @PostMapping("/{id}/complete")
    public ApiResponse<OrderResponse> complete(@PathVariable long id) {
        return ApiResponse.success(orderService.complete(id));
    }
}
