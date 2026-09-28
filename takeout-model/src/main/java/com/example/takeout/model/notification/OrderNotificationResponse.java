package com.example.takeout.model.notification;

import com.example.takeout.model.order.OrderStatus;
import com.example.takeout.model.order.PaymentStatus;
import java.time.Instant;

public record OrderNotificationResponse(
        String eventId,
        OrderNotificationType type,
        long orderId,
        String orderNumber,
        long userId,
        OrderStatus status,
        PaymentStatus paymentStatus,
        Instant occurredAt
) {
}
