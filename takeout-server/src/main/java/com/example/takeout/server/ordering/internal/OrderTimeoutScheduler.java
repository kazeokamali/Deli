package com.example.takeout.server.ordering.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        prefix = "app.order",
        name = "timeout-scheduler-enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class OrderTimeoutScheduler {
    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutScheduler.class);

    private final OrderTimeoutService orderTimeoutService;

    public OrderTimeoutScheduler(OrderTimeoutService orderTimeoutService) {
        this.orderTimeoutService = orderTimeoutService;
    }

    @Scheduled(
            fixedDelayString = "${app.order.timeout-scan-delay:PT1M}",
            initialDelayString = "${app.order.timeout-initial-delay:PT1M}"
    )
    public void closeExpiredOrders() {
        int closed = orderTimeoutService.closeExpiredOrders();
        if (closed > 0) {
            log.info("Closed {} unpaid orders after payment timeout", closed);
        }
    }
}
