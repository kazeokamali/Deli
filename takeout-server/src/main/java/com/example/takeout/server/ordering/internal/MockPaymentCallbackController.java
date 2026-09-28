package com.example.takeout.server.ordering.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.payment.MockPaymentCallbackRequest;
import com.example.takeout.model.payment.PaymentOrderResponse;
import com.example.takeout.server.ordering.internal.PaymentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments/mock/callback")
public class MockPaymentCallbackController {
    public static final String SIGNATURE_HEADER = "X-Payment-Signature";

    private final PaymentService paymentService;

    public MockPaymentCallbackController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ApiResponse<PaymentOrderResponse> callback(
            @Valid @RequestBody MockPaymentCallbackRequest request,
            @RequestHeader(SIGNATURE_HEADER) String signature
    ) {
        return ApiResponse.success(paymentService.handleMockCallback(request, signature));
    }
}
