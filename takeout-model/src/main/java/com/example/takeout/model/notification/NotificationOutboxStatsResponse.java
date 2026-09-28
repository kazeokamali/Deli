package com.example.takeout.model.notification;

public record NotificationOutboxStatsResponse(
        long pending,
        long processing,
        long published,
        long dead
) {
}
