package com.example.takeout.model.store;

import jakarta.validation.constraints.NotNull;

public record StoreStatusUpdateRequest(
        @NotNull StoreStatus status
) {
}
