package com.example.takeout.model.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentOrderResponse(
        long id,
        String paymentNumber,
        long orderId,
        BigDecimal amount,
        PaymentOrderStatus status,
        String provider,
        String providerTransactionId,
        LocalDateTime expiresAt,
        LocalDateTime paidAt,
        LocalDateTime refundedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
