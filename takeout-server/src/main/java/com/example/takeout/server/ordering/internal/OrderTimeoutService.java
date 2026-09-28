package com.example.takeout.server.ordering.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.model.notification.OrderNotificationType;
import com.example.takeout.model.order.CustomerOrder;
import com.example.takeout.model.order.OrderStatus;
import com.example.takeout.server.shared.OrderLifecycleProperties;
import com.example.takeout.server.ordering.internal.CustomerOrderMapper;
import com.example.takeout.server.notification.OrderNotificationAudience;
import com.example.takeout.server.notification.OrderNotificationPublisher;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderTimeoutService {
    public static final String TIMEOUT_REASON = "payment timeout";

    private final CustomerOrderMapper customerOrderMapper;
    private final PaymentService paymentService;
    private final OrderNotificationPublisher notificationPublisher;
    private final OrderLifecycleProperties properties;

    public OrderTimeoutService(
            CustomerOrderMapper customerOrderMapper,
            PaymentService paymentService,
            OrderNotificationPublisher notificationPublisher,
            OrderLifecycleProperties properties
    ) {
        this.customerOrderMapper = customerOrderMapper;
        this.paymentService = paymentService;
        this.notificationPublisher = notificationPublisher;
        this.properties = properties;
    }

    @Transactional
    public int closeExpiredOrders() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = now.minus(properties.paymentTimeout());
        List<CustomerOrder> orders = customerOrderMapper.selectList(
                Wrappers.<CustomerOrder>lambdaQuery()
                        .eq(CustomerOrder::getStatus, OrderStatus.PENDING_PAYMENT)
                        .le(CustomerOrder::getCreatedAt, cutoff)
                        .orderByAsc(CustomerOrder::getCreatedAt)
                        .orderByAsc(CustomerOrder::getId)
                        .last("LIMIT " + properties.timeoutBatchSize())
        );

        int closed = 0;
        for (CustomerOrder order : orders) {
            order.setStatus(OrderStatus.CANCELLED);
            order.setCancelReason(TIMEOUT_REASON);
            order.setCancelledAt(now);
            order.setUpdatedAt(now);
            if (customerOrderMapper.updateById(order) != 1) {
                continue;
            }
            paymentService.cancelForOrder(order.getId());
            notificationPublisher.publish(
                    OrderNotificationAudience.USER,
                    OrderNotificationType.ORDER_STATUS_CHANGED,
                    order
            );
            closed++;
        }
        return closed;
    }
}
