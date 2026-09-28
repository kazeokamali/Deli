package com.example.takeout.server.store;

import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.store.StoreStatus;
import com.example.takeout.model.store.StoreStatusResponse;
import com.example.takeout.server.notification.StoreStatusChangedEvent;
import com.example.takeout.server.store.internal.StoreStatusRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
public class StoreStatusService {
    private final StoreStatusRepository storeStatusRepository;
    private final ApplicationEventPublisher eventPublisher;

    public StoreStatusService(
            StoreStatusRepository storeStatusRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.storeStatusRepository = storeStatusRepository;
        this.eventPublisher = eventPublisher;
    }

    public StoreStatusResponse getStatus() {
        return new StoreStatusResponse(storeStatusRepository.get());
    }

    public StoreStatusResponse update(StoreStatus status) {
        storeStatusRepository.set(status);
        StoreStatusResponse response = new StoreStatusResponse(status);
        eventPublisher.publishEvent(new StoreStatusChangedEvent(response));
        return response;
    }

    public void requireOpen() {
        if (storeStatusRepository.get() != StoreStatus.OPEN) {
            throw new BusinessException(ErrorCode.CONFLICT, "store is closed");
        }
    }
}
