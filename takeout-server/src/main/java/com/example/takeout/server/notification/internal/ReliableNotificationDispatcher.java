package com.example.takeout.server.notification.internal;

import com.example.takeout.model.notification.NotificationOutbox;
import com.example.takeout.model.notification.OrderNotificationResponse;
import com.example.takeout.server.notification.OrderNotificationAudience;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ReliableNotificationDispatcher {
    private static final Logger log = LoggerFactory.getLogger(ReliableNotificationDispatcher.class);
    private static final int MAX_ERROR_LENGTH = 512;

    private final NotificationOutboxClaimService claimService;
    private final RealtimeNotificationListener realtimeGateway;
    private final NotificationOutboxProperties properties;
    private final ObjectMapper objectMapper;
    private final String workerId = UUID.randomUUID().toString();

    public ReliableNotificationDispatcher(
            NotificationOutboxClaimService claimService,
            RealtimeNotificationListener realtimeGateway,
            NotificationOutboxProperties properties,
            ObjectMapper objectMapper
    ) {
        this.claimService = claimService;
        this.realtimeGateway = realtimeGateway;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public int dispatchPending() {
        List<NotificationOutbox> messages = claimService.claimAvailable(workerId);
        messages.forEach(this::deliver);
        return messages.size();
    }

    public boolean dispatch(long outboxId) {
        NotificationOutbox message = claimService.claimById(outboxId, workerId);
        if (message == null) {
            return false;
        }
        deliver(message);
        return true;
    }

    private void deliver(NotificationOutbox message) {
        try {
            OrderNotificationResponse notification = objectMapper.readValue(
                    message.getPayload(),
                    OrderNotificationResponse.class
            );
            realtimeGateway.sendOrderNotification(
                    OrderNotificationAudience.valueOf(message.getAudience()),
                    notification
            );
            claimService.markPublished(message.getId(), workerId);
        } catch (Exception exception) {
            String error = errorMessage(exception);
            claimService.markFailed(
                    message,
                    workerId,
                    error,
                    retryDelay(message.getAttemptCount())
            );
            log.warn(
                    "Notification outbox delivery failed for event {} on attempt {}: {}",
                    message.getEventId(),
                    message.getAttemptCount(),
                    error
            );
        }
    }

    private Duration retryDelay(int attemptCount) {
        Duration delay = properties.initialRetryDelay();
        for (int attempt = 1;
                attempt < attemptCount && delay.compareTo(properties.maxRetryDelay()) < 0;
                attempt++) {
            if (delay.compareTo(properties.maxRetryDelay().dividedBy(2)) > 0) {
                return properties.maxRetryDelay();
            }
            delay = delay.multipliedBy(2);
        }
        return delay.compareTo(properties.maxRetryDelay()) > 0
                ? properties.maxRetryDelay()
                : delay;
    }

    private String errorMessage(Exception exception) {
        String message = exception.getMessage();
        String value = exception.getClass().getSimpleName()
                + (message == null ? "" : ": " + message);
        return value.length() <= MAX_ERROR_LENGTH
                ? value
                : value.substring(0, MAX_ERROR_LENGTH);
    }
}
