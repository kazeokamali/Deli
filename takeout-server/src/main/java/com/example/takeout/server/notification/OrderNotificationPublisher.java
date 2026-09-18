package com.example.takeout.server.notification;

import com.example.takeout.model.notification.OrderNotificationResponse;
import com.example.takeout.model.notification.OrderNotificationType;
import com.example.takeout.model.order.CustomerOrder;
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
        eventPublisher.publishEvent(new OrderNotificationEvent(
                audience,
                new OrderNotificationResponse(
                        type,
                        orderId,
                        orderNumber,
                        userId,
                        status,
                        paymentStatus,
                        Instant.now()
                )
        ));
    }
}
