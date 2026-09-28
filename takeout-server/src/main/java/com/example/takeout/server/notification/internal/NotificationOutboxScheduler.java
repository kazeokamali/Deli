package com.example.takeout.server.notification.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        prefix = "app.notification.outbox",
        name = "scheduler-enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class NotificationOutboxScheduler {
    private static final Logger log = LoggerFactory.getLogger(NotificationOutboxScheduler.class);

    private final ReliableNotificationDispatcher dispatcher;

    public NotificationOutboxScheduler(ReliableNotificationDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Scheduled(
            fixedDelayString = "${app.notification.outbox.poll-delay:PT5S}",
            initialDelayString = "${app.notification.outbox.scheduler-initial-delay:PT5S}"
    )
    public void publishPendingNotifications() {
        int claimed = dispatcher.dispatchPending();
        if (claimed > 0) {
            log.debug("Claimed {} notification outbox messages", claimed);
        }
    }
}
