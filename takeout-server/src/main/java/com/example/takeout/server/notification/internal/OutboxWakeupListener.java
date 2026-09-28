package com.example.takeout.server.notification.internal;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OutboxWakeupListener {
    private final ReliableNotificationDispatcher dispatcher;

    public OutboxWakeupListener(ReliableNotificationDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOutboxReady(OutboxReadyEvent event) {
        dispatcher.dispatch(event.outboxId());
    }
}
