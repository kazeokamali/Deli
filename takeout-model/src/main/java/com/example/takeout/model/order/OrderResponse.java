package com.example.takeout.model.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderNumber,
        Long userId,
        OrderStatus status,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        Integer itemCount,
        String remark,
        String cancelReason,
        String receiverName,
        String phone,
        String province,
        String city,
        String district,
        String addressDetail,
        LocalDateTime paidAt,
        LocalDateTime acceptedAt,
        LocalDateTime dispatchedAt,
        LocalDateTime completedAt,
        LocalDateTime cancelledAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<OrderItemResponse> items
) {
}
