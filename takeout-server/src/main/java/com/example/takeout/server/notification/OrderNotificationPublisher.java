package com.example.takeout.server.notification;

import com.example.takeout.model.notification.OrderNotificationResponse;
import com.example.takeout.model.notification.OrderNotificationType;
import com.example.takeout.model.notification.NotificationOutbox;
import com.example.takeout.model.notification.NotificationOutboxStatus;
import com.example.takeout.model.order.CustomerOrder;
import com.example.takeout.model.order.OrderResponse;
import com.example.takeout.server.notification.internal.NotificationOutboxMapper;
import com.example.takeout.server.notification.internal.OutboxReadyEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class OrderNotificationPublisher {
    private static final String AGGREGATE_TYPE = "ORDER";

    private final ApplicationEventPublisher eventPublisher;
    private final NotificationOutboxMapper outboxMapper;
    private final ObjectMapper objectMapper;

    public OrderNotificationPublisher(
            ApplicationEventPublisher eventPublisher,
            NotificationOutboxMapper outboxMapper,
            ObjectMapper objectMapper
    ) {
        this.eventPublisher = eventPublisher;
        this.outboxMapper = outboxMapper;
        this.objectMapper = objectMapper;
    }

    public void publish(
            OrderNotificationAudience audience,
            OrderNotificationType type,
            OrderResponse order
    ) {
        publish(
                audience,
                type,
                order.id(),
                order.orderNumber(),
                order.userId(),
                order.status(),
                order.paymentStatus()
        );
    }

    public void publish(
            OrderNotificationAudience audience,
            OrderNotificationType type,
            CustomerOrder order
    ) {
        publish(
                audience,
                type,
                order.getId(),
                order.getOrderNumber(),
                order.getUserId(),
                order.getStatus(),
                order.getPaymentStatus()
        );
    }

    private void publish(
            OrderNotificationAudience audience,
            OrderNotificationType type,
            long orderId,
            String orderNumber,
            long userId,
            com.example.takeout.model.order.OrderStatus status,
            com.example.takeout.model.order.PaymentStatus paymentStatus
    ) {
        String eventId = UUID.randomUUID().toString();
        Instant occurredAt = Instant.now();
        OrderNotificationResponse notification = new OrderNotificationResponse(
                eventId,
                type,
                orderId,
                orderNumber,
                userId,
                status,
                paymentStatus,
                occurredAt
        );
        NotificationOutbox outbox = new NotificationOutbox();
        outbox.setEventId(eventId);
        outbox.setAggregateType(AGGREGATE_TYPE);
        outbox.setAggregateId(orderId);
        outbox.setEventType(type.name());
        outbox.setAudience(audience.name());
        outbox.setPayload(toJson(notification));
        outbox.setStatus(NotificationOutboxStatus.PENDING);
        outbox.setAttemptCount(0);
        outbox.setNextAttemptAt(LocalDateTime.now());
        outbox.setCreatedAt(LocalDateTime.now());
        outboxMapper.insert(outbox);
        eventPublisher.publishEvent(new OutboxReadyEvent(outbox.getId()));
    }

    private String toJson(OrderNotificationResponse notification) {
        try {
            return objectMapper.writeValueAsString(notification);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("failed to serialize order notification", exception);
        }
    }
}
