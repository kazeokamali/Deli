package com.example.takeout.server.shared;

import com.example.takeout.model.store.StoreStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.store-status")
public record StoreStatusProperties(
        @NotBlank String redisKey,
        @NotNull StoreStatus defaultStatus
) {
}
