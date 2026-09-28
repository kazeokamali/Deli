package com.example.takeout.model.notification;

import java.time.LocalDateTime;

public record NotificationOutboxItemResponse(
        long id,
        String eventId,
        String aggregateType,
        long aggregateId,
        String eventType,
        String audience,
        NotificationOutboxStatus status,
        int attemptCount,
        LocalDateTime nextAttemptAt,
        String lastError,
        LocalDateTime createdAt,
        LocalDateTime publishedAt
) {
}
