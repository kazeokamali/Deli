package com.example.takeout.model.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderSummaryResponse(
        Long id,
        String orderNumber,
        Long userId,
        OrderStatus status,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        Integer itemCount,
        String receiverName,
        String phone,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
