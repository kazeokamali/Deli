package com.example.takeout.server.notification.internal;

import com.example.takeout.server.notification.OrderNotificationAudience;
import com.example.takeout.server.notification.StoreStatusChangedEvent;
import com.example.takeout.model.notification.OrderNotificationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class RealtimeNotificationListener {
    public static final String ADMIN_ORDER_TOPIC = "/topic/admin/orders";
    public static final String USER_ORDER_QUEUE = "/queue/orders";
    public static final String STORE_STATUS_TOPIC = "/topic/store/status";
    public static final String USER_DESTINATION_PREFIX = "USER:";

    private static final Logger log = LoggerFactory.getLogger(RealtimeNotificationListener.class);

    private final SimpMessagingTemplate messagingTemplate;

    public RealtimeNotificationListener(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void sendOrderNotification(
            OrderNotificationAudience audience,
            OrderNotificationResponse notification
    ) {
        if (audience == OrderNotificationAudience.ADMIN
                || audience == OrderNotificationAudience.BOTH) {
            messagingTemplate.convertAndSend(ADMIN_ORDER_TOPIC, notification);
        }
        if (audience == OrderNotificationAudience.USER
                || audience == OrderNotificationAudience.BOTH) {
            messagingTemplate.convertAndSendToUser(
                    USER_DESTINATION_PREFIX + notification.userId(),
                    USER_ORDER_QUEUE,
                    notification
            );
        }
    }

    @EventListener
    public void onStoreStatusChanged(StoreStatusChangedEvent event) {
        try {
            messagingTemplate.convertAndSend(STORE_STATUS_TOPIC, event.status());
        } catch (RuntimeException exception) {
            log.error("Failed to deliver store status notification", exception);
        }
    }
}
