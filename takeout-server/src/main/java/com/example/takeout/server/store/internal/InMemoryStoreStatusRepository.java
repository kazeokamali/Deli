package com.example.takeout.server.store.internal;

import com.example.takeout.model.store.StoreStatus;
import com.example.takeout.server.shared.StoreStatusProperties;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(
        prefix = "app.store-status",
        name = "backend",
        havingValue = "memory"
)
public class InMemoryStoreStatusRepository implements StoreStatusRepository {
    private final AtomicReference<StoreStatus> status;

    public InMemoryStoreStatusRepository(StoreStatusProperties properties) {
        this.status = new AtomicReference<>(properties.defaultStatus());
    }

    @Override
    public StoreStatus get() {
        return status.get();
    }

    @Override
    public void set(StoreStatus status) {
        this.status.set(status);
    }
}
