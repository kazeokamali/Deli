package com.example.takeout.server.notification.internal;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.notification.outbox")
public record NotificationOutboxProperties(
        @Min(1) @Max(200) int batchSize,
        @Min(1) @Max(20) int maxAttempts,
        @NotNull Duration lockTimeout,
        @NotNull Duration initialRetryDelay,
        @NotNull Duration maxRetryDelay
) {
}
