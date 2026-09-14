package com.example.takeout.server.store;

import com.example.takeout.model.store.StoreStatus;

public interface StoreStatusRepository {
    StoreStatus get();

    void set(StoreStatus status);
}
