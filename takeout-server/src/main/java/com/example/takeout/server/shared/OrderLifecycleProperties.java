package com.example.takeout.server.shared;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.order")
public record OrderLifecycleProperties(
        @NotNull Duration paymentTimeout,
        @Min(1) @Max(500) int timeoutBatchSize
) {
}
