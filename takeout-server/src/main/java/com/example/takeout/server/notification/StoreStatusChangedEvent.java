package com.example.takeout.server.notification;

import com.example.takeout.model.store.StoreStatusResponse;

public record StoreStatusChangedEvent(
        StoreStatusResponse status
) {
}
