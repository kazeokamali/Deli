package com.example.takeout.server.ordering.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.common.PageResponse;
import com.example.takeout.model.order.OrderCreateRequest;
import com.example.takeout.model.order.OrderReasonRequest;
import com.example.takeout.model.order.OrderResponse;
import com.example.takeout.model.order.OrderStatus;
import com.example.takeout.model.order.OrderSummaryResponse;
import com.example.takeout.server.shared.OpenApiConfig;
import com.example.takeout.server.identity.CurrentUser;
import com.example.takeout.server.ordering.internal.OrderService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/user/orders")
@PreAuthorize("hasRole('USER')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class UserOrderController {
    private final OrderService orderService;
    private final CurrentUser currentUser;

    public UserOrderController(OrderService orderService, CurrentUser currentUser) {
        this.orderService = orderService;
        this.currentUser = currentUser;
    }

    @GetMapping
    public ApiResponse<PageResponse<OrderSummaryResponse>> findPage(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") @Min(1) long page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
            @RequestParam(required = false) OrderStatus status
    ) {
        return ApiResponse.success(orderService.findUserPage(
                currentUser.id(jwt),
                page,
                size,
                status
        ));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderResponse> findById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id
    ) {
        return ApiResponse.success(orderService.findUserById(currentUser.id(jwt), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OrderResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "Idempotency-Key", required = false)
            @Size(min = 8, max = 64) String idempotencyKey,
            @Valid @RequestBody OrderCreateRequest request
    ) {
        return ApiResponse.success(orderService.create(
                currentUser.id(jwt),
                request,
                idempotencyKey
        ));
    }

    @PostMapping("/{id}/pay")
    public ApiResponse<OrderResponse> pay(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id
    ) {
        return ApiResponse.success(orderService.pay(currentUser.id(jwt), id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<OrderResponse> cancel(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody OrderReasonRequest request
    ) {
        return ApiResponse.success(orderService.cancel(currentUser.id(jwt), id, request));
    }

    @PostMapping("/{id}/remind")
    public ApiResponse<OrderResponse> remind(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id
    ) {
        return ApiResponse.success(orderService.remind(currentUser.id(jwt), id));
    }
}
