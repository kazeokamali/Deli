package com.example.takeout.server.notification;

import com.example.takeout.model.notification.OrderNotificationResponse;
import com.example.takeout.model.notification.OrderNotificationType;
import com.example.takeout.model.order.OrderResponse;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class OrderNotificationPublisher {
    private final ApplicationEventPublisher eventPublisher;

    public OrderNotificationPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void publish(
            OrderNotificationAudience audience,
            OrderNotificationType type,
            OrderResponse order
    ) {
        eventPublisher.publishEvent(new OrderNotificationEvent(
                audience,
                new OrderNotificationResponse(
                        type,
                        order.id(),
                        order.orderNumber(),
                        order.userId(),
                        order.status(),
                        order.paymentStatus(),
                        Instant.now()
                )
        ));
    }
}
