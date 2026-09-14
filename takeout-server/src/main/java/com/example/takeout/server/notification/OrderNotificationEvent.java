package com.example.takeout.server.notification;

import com.example.takeout.model.notification.OrderNotificationResponse;

public record OrderNotificationEvent(
        OrderNotificationAudience audience,
        OrderNotificationResponse notification
) {
}
