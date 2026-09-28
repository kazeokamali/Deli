package com.example.takeout.server.ordering.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.payment.PaymentOrderResponse;
import com.example.takeout.server.shared.OpenApiConfig;
import com.example.takeout.server.identity.CurrentUser;
import com.example.takeout.server.ordering.internal.PaymentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user/orders/{orderId}/payment")
@PreAuthorize("hasRole('USER')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class UserPaymentController {
    private final PaymentService paymentService;
    private final CurrentUser currentUser;

    public UserPaymentController(PaymentService paymentService, CurrentUser currentUser) {
        this.paymentService = paymentService;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PaymentOrderResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long orderId
    ) {
        return ApiResponse.success(paymentService.create(currentUser.id(jwt), orderId));
    }

    @GetMapping
    public ApiResponse<PaymentOrderResponse> find(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long orderId
    ) {
        return ApiResponse.success(paymentService.findByOrder(currentUser.id(jwt), orderId));
    }
}
