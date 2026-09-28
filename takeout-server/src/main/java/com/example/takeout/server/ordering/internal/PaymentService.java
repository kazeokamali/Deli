package com.example.takeout.server.ordering.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.notification.OrderNotificationType;
import com.example.takeout.model.order.CustomerOrder;
import com.example.takeout.model.order.OrderStatus;
import com.example.takeout.model.order.PaymentStatus;
import com.example.takeout.model.payment.MockPaymentCallbackRequest;
import com.example.takeout.model.payment.PaymentOrder;
import com.example.takeout.model.payment.PaymentOrderResponse;
import com.example.takeout.model.payment.PaymentOrderStatus;
import com.example.takeout.server.shared.OrderLifecycleProperties;
import com.example.takeout.server.ordering.internal.CustomerOrderMapper;
import com.example.takeout.server.ordering.internal.PaymentOrderMapper;
import com.example.takeout.server.notification.OrderNotificationAudience;
import com.example.takeout.server.notification.OrderNotificationPublisher;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PaymentService {
    private static final String PROVIDER = "MOCK";

    private final PaymentOrderMapper paymentOrderMapper;
    private final CustomerOrderMapper customerOrderMapper;
    private final PaymentSignatureService signatureService;
    private final OrderNotificationPublisher notificationPublisher;
    private final OrderLifecycleProperties orderProperties;

    public PaymentService(
            PaymentOrderMapper paymentOrderMapper,
            CustomerOrderMapper customerOrderMapper,
            PaymentSignatureService signatureService,
            OrderNotificationPublisher notificationPublisher,
            OrderLifecycleProperties orderProperties
    ) {
        this.paymentOrderMapper = paymentOrderMapper;
        this.customerOrderMapper = customerOrderMapper;
        this.signatureService = signatureService;
        this.notificationPublisher = notificationPublisher;
        this.orderProperties = orderProperties;
    }

    @Transactional
    public PaymentOrderResponse create(long userId, long orderId) {
        CustomerOrder order = requireOwnedOrder(userId, orderId, false);
        PaymentOrder existing = findByOrderId(orderId);
        if (existing != null) {
            return toResponse(existing);
        }
        requirePendingPayment(order);

        LocalDateTime now = LocalDateTime.now();
        PaymentOrder payment = new PaymentOrder();
        payment.setPaymentNumber(randomNumber());
        payment.setOrderId(orderId);
        payment.setUserId(userId);
        payment.setAmount(order.getTotalAmount());
        payment.setStatus(PaymentOrderStatus.PENDING);
        payment.setProvider(PROVIDER);
        payment.setExpiresAt(now.plus(orderProperties.paymentTimeout()));
        payment.setCreatedAt(now);
        payment.setUpdatedAt(now);
        payment.setVersion(0);
        try {
            paymentOrderMapper.insert(payment);
        } catch (DuplicateKeyException exception) {
            PaymentOrder concurrentPayment = findByOrderIdForUpdate(orderId);
            if (concurrentPayment != null) {
                return toResponse(concurrentPayment);
            }
            throw new BusinessException(ErrorCode.CONFLICT, "payment order already exists");
        }
        return toResponse(payment);
    }

    public PaymentOrderResponse findByOrder(long userId, long orderId) {
        requireOwnedOrder(userId, orderId, false);
        PaymentOrder payment = findByOrderId(orderId);
        if (payment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "payment order not found");
        }
        return toResponse(payment);
    }

    @Transactional
    public PaymentOrderResponse payImmediately(long userId, long orderId) {
        CustomerOrder order = requireOwnedOrder(userId, orderId, true);
        requirePendingPayment(order);
        PaymentOrder payment = findByOrderId(orderId);
        if (payment == null) {
            LocalDateTime now = LocalDateTime.now();
            payment = new PaymentOrder();
            payment.setPaymentNumber(randomNumber());
            payment.setOrderId(orderId);
            payment.setUserId(userId);
            payment.setAmount(order.getTotalAmount());
            payment.setStatus(PaymentOrderStatus.PENDING);
            payment.setProvider(PROVIDER);
            payment.setExpiresAt(now.plus(orderProperties.paymentTimeout()));
            payment.setCreatedAt(now);
            payment.setUpdatedAt(now);
            payment.setVersion(0);
            paymentOrderMapper.insert(payment);
        }
        return confirm(
                payment,
                "mock_" + UUID.randomUUID().toString().replace("-", ""),
                payment.getAmount(),
                order
        );
    }

    @Transactional
    public PaymentOrderResponse handleMockCallback(
            MockPaymentCallbackRequest request,
            String signature
    ) {
        signatureService.verify(request, signature);
        PaymentOrder payment = paymentOrderMapper.selectOne(
                Wrappers.<PaymentOrder>lambdaQuery()
                        .eq(PaymentOrder::getPaymentNumber, request.paymentNumber())
                        .last("FOR UPDATE")
        );
        if (payment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "payment order not found");
        }
        if (payment.getAmount().compareTo(request.amount()) != 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "payment amount does not match");
        }
        PaymentOrder reusedTransaction = paymentOrderMapper.selectOne(
                Wrappers.<PaymentOrder>lambdaQuery()
                        .eq(PaymentOrder::getProviderTransactionId,
                                request.providerTransactionId())
        );
        if (reusedTransaction != null && !reusedTransaction.getId().equals(payment.getId())) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "provider transaction was already used"
            );
        }
        if (payment.getStatus() == PaymentOrderStatus.SUCCESS
                || payment.getStatus() == PaymentOrderStatus.REFUNDED) {
            if (request.providerTransactionId().equals(payment.getProviderTransactionId())) {
                return toResponse(payment);
            }
            throw new BusinessException(ErrorCode.CONFLICT, "payment was already processed");
        }

        CustomerOrder order = requireOrder(payment.getOrderId(), true);
        return confirm(
                payment,
                request.providerTransactionId(),
                request.amount(),
                order
        );
    }

    @Transactional
    public void cancelForOrder(long orderId) {
        PaymentOrder payment = findByOrderId(orderId);
        if (payment == null
                || payment.getStatus() == PaymentOrderStatus.CLOSED
                || payment.getStatus() == PaymentOrderStatus.REFUNDED) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (payment.getStatus() == PaymentOrderStatus.SUCCESS) {
            payment.setStatus(PaymentOrderStatus.REFUNDED);
            payment.setRefundedAt(now);
        } else {
            payment.setStatus(PaymentOrderStatus.CLOSED);
        }
        payment.setUpdatedAt(now);
        updatePayment(payment);
    }

    private PaymentOrderResponse confirm(
            PaymentOrder payment,
            String providerTransactionId,
            java.math.BigDecimal amount,
            CustomerOrder order
    ) {
        if (payment.getAmount().compareTo(amount) != 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "payment amount does not match");
        }
        LocalDateTime now = LocalDateTime.now();
        payment.setProviderTransactionId(providerTransactionId);
        payment.setPaidAt(now);
        payment.setUpdatedAt(now);

        if (order.getStatus() == OrderStatus.CANCELLED) {
            payment.setStatus(PaymentOrderStatus.REFUNDED);
            payment.setRefundedAt(now);
            updatePayment(payment);
            if (order.getPaymentStatus() != PaymentStatus.REFUNDED) {
                order.setPaymentStatus(PaymentStatus.REFUNDED);
                order.setUpdatedAt(now);
                updateOrder(order);
                notificationPublisher.publish(
                        OrderNotificationAudience.USER,
                        OrderNotificationType.ORDER_STATUS_CHANGED,
                        order
                );
            }
            return toResponse(payment);
        }

        requirePendingPayment(order);
        payment.setStatus(PaymentOrderStatus.SUCCESS);
        updatePayment(payment);

        order.setStatus(OrderStatus.PENDING_ACCEPTANCE);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaidAt(now);
        order.setUpdatedAt(now);
        updateOrder(order);
        notificationPublisher.publish(
                OrderNotificationAudience.ADMIN,
                OrderNotificationType.NEW_ORDER,
                order
        );
        notificationPublisher.publish(
                OrderNotificationAudience.USER,
                OrderNotificationType.ORDER_STATUS_CHANGED,
                order
        );
        return toResponse(payment);
    }

    private CustomerOrder requireOwnedOrder(long userId, long orderId, boolean forUpdate) {
        var query = Wrappers.<CustomerOrder>lambdaQuery()
                .eq(CustomerOrder::getId, orderId)
                .eq(CustomerOrder::getUserId, userId);
        if (forUpdate) {
            query.last("FOR UPDATE");
        }
        CustomerOrder order = customerOrderMapper.selectOne(query);
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "order not found");
        }
        return order;
    }

    private CustomerOrder requireOrder(long orderId, boolean forUpdate) {
        var query = Wrappers.<CustomerOrder>lambdaQuery().eq(CustomerOrder::getId, orderId);
        if (forUpdate) {
            query.last("FOR UPDATE");
        }
        CustomerOrder order = customerOrderMapper.selectOne(query);
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "order not found");
        }
        return order;
    }

    private void requirePendingPayment(CustomerOrder order) {
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT
                || order.getPaymentStatus() != PaymentStatus.UNPAID) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "order cannot be paid from " + order.getStatus()
            );
        }
    }

    private PaymentOrder findByOrderId(long orderId) {
        return paymentOrderMapper.selectOne(Wrappers.<PaymentOrder>lambdaQuery()
                .eq(PaymentOrder::getOrderId, orderId));
    }

    private PaymentOrder findByOrderIdForUpdate(long orderId) {
        return paymentOrderMapper.selectOne(Wrappers.<PaymentOrder>lambdaQuery()
                .eq(PaymentOrder::getOrderId, orderId)
                .last("FOR UPDATE"));
    }

    private void updatePayment(PaymentOrder payment) {
        try {
            if (paymentOrderMapper.updateById(payment) != 1) {
                throw new BusinessException(
                        ErrorCode.CONFLICT,
                        "payment was updated concurrently"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "provider transaction was already used"
            );
        }
    }

    private void updateOrder(CustomerOrder order) {
        if (customerOrderMapper.updateById(order) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "order was updated concurrently");
        }
    }

    private PaymentOrderResponse toResponse(PaymentOrder payment) {
        return new PaymentOrderResponse(
                payment.getId(),
                payment.getPaymentNumber(),
                payment.getOrderId(),
                payment.getAmount(),
                payment.getStatus(),
                payment.getProvider(),
                payment.getProviderTransactionId(),
                payment.getExpiresAt(),
                payment.getPaidAt(),
                payment.getRefundedAt(),
                payment.getCreatedAt(),
                payment.getUpdatedAt()
        );
    }

    private String randomNumber() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
