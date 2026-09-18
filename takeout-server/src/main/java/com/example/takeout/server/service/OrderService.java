package com.example.takeout.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.common.PageResponse;
import com.example.takeout.model.address.UserAddress;
import com.example.takeout.model.cart.CartItem;
import com.example.takeout.model.notification.OrderNotificationType;
import com.example.takeout.model.order.CustomerOrder;
import com.example.takeout.model.order.OrderCreateRequest;
import com.example.takeout.model.order.OrderItem;
import com.example.takeout.model.order.OrderItemResponse;
import com.example.takeout.model.order.OrderReasonRequest;
import com.example.takeout.model.order.OrderResponse;
import com.example.takeout.model.order.OrderStatus;
import com.example.takeout.model.order.OrderSubmission;
import com.example.takeout.model.order.OrderSummaryResponse;
import com.example.takeout.model.order.PaymentStatus;
import com.example.takeout.server.mapper.CartItemMapper;
import com.example.takeout.server.mapper.CustomerOrderMapper;
import com.example.takeout.server.mapper.OrderItemMapper;
import com.example.takeout.server.mapper.OrderSubmissionMapper;
import com.example.takeout.server.mapper.UserAddressMapper;
import com.example.takeout.server.notification.OrderNotificationAudience;
import com.example.takeout.server.notification.OrderNotificationPublisher;
import com.example.takeout.server.service.PurchasableProductService.ProductKey;
import com.example.takeout.server.service.PurchasableProductService.ProductSnapshot;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class OrderService {
    private static final Set<OrderStatus> USER_CANCELLABLE_STATUSES = Set.of(
            OrderStatus.PENDING_PAYMENT,
            OrderStatus.PENDING_ACCEPTANCE
    );
    private static final Set<OrderStatus> USER_REMINDABLE_STATUSES = Set.of(
            OrderStatus.PENDING_ACCEPTANCE,
            OrderStatus.PREPARING,
            OrderStatus.READY_FOR_DELIVERY,
            OrderStatus.DELIVERING
    );

    private final CustomerOrderMapper customerOrderMapper;
    private final OrderItemMapper orderItemMapper;
    private final UserAddressMapper userAddressMapper;
    private final CartItemMapper cartItemMapper;
    private final OrderSubmissionMapper orderSubmissionMapper;
    private final PurchasableProductService purchasableProductService;
    private final StoreStatusService storeStatusService;
    private final OrderNotificationPublisher notificationPublisher;
    private final PaymentService paymentService;

    public OrderService(
            CustomerOrderMapper customerOrderMapper,
            OrderItemMapper orderItemMapper,
            UserAddressMapper userAddressMapper,
            CartItemMapper cartItemMapper,
            OrderSubmissionMapper orderSubmissionMapper,
            PurchasableProductService purchasableProductService,
            StoreStatusService storeStatusService,
            OrderNotificationPublisher notificationPublisher,
            PaymentService paymentService
    ) {
        this.customerOrderMapper = customerOrderMapper;
        this.orderItemMapper = orderItemMapper;
        this.userAddressMapper = userAddressMapper;
        this.cartItemMapper = cartItemMapper;
        this.orderSubmissionMapper = orderSubmissionMapper;
        this.purchasableProductService = purchasableProductService;
        this.storeStatusService = storeStatusService;
        this.notificationPublisher = notificationPublisher;
        this.paymentService = paymentService;
    }

    public PageResponse<OrderSummaryResponse> findUserPage(
            long userId,
            long page,
            long size,
            OrderStatus status
    ) {
        LambdaQueryWrapper<CustomerOrder> query = Wrappers.<CustomerOrder>lambdaQuery()
                .eq(CustomerOrder::getUserId, userId)
                .eq(status != null, CustomerOrder::getStatus, status)
                .orderByDesc(CustomerOrder::getCreatedAt)
                .orderByDesc(CustomerOrder::getId);
        return toPageResponse(customerOrderMapper.selectPage(new Page<>(page, size), query));
    }

    public PageResponse<OrderSummaryResponse> findAdminPage(
            long page,
            long size,
            OrderStatus status,
            String orderNumber,
            Long userId
    ) {
        LambdaQueryWrapper<CustomerOrder> query = Wrappers.<CustomerOrder>lambdaQuery()
                .eq(status != null, CustomerOrder::getStatus, status)
                .eq(userId != null, CustomerOrder::getUserId, userId)
                .likeRight(
                        StringUtils.hasText(orderNumber),
                        CustomerOrder::getOrderNumber,
                        normalizedNullable(orderNumber)
                )
                .orderByDesc(CustomerOrder::getCreatedAt)
                .orderByDesc(CustomerOrder::getId);
        return toPageResponse(customerOrderMapper.selectPage(new Page<>(page, size), query));
    }

    public OrderResponse findUserById(long userId, long id) {
        return toResponse(requireOwnedOrder(userId, id));
    }

    public OrderResponse findAdminById(long id) {
        return toResponse(requireOrder(id));
    }

    @Transactional
    public OrderResponse create(long userId, OrderCreateRequest request) {
        return create(userId, request, null);
    }

    @Transactional
    public OrderResponse create(
            long userId,
            OrderCreateRequest request,
            String idempotencyKey
    ) {
        OrderSubmission submission = reserveSubmission(userId, idempotencyKey);
        if (submission != null && submission.getOrderId() != null) {
            return toResponse(requireOwnedOrder(userId, submission.getOrderId()));
        }
        storeStatusService.requireOpen();
        UserAddress address = requireOwnedAddress(userId, request.addressId());
        List<CartItem> cartItems = cartItemMapper.selectList(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getSelected, true)
                .orderByAsc(CartItem::getId)
                .last("FOR UPDATE"));
        if (cartItems.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "at least one cart item must be selected"
            );
        }

        List<ProductKey> productKeys = cartItems.stream()
                .map(item -> new ProductKey(item.getItemType(), item.getItemId()))
                .toList();
        Map<ProductKey, ProductSnapshot> products =
                purchasableProductService.requireAvailable(productKeys);
        List<OrderItem> orderItems = cartItems.stream()
                .map(item -> toOrderItem(item, products.get(new ProductKey(
                        item.getItemType(),
                        item.getItemId()
                ))))
                .toList();
        BigDecimal totalAmount = orderItems.stream()
                .map(OrderItem::getLineAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int itemCount = orderItems.stream().mapToInt(OrderItem::getQuantity).sum();
        LocalDateTime now = LocalDateTime.now();

        CustomerOrder order = new CustomerOrder();
        order.setOrderNumber(UUID.randomUUID().toString().replace("-", ""));
        order.setUserId(userId);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setPaymentStatus(PaymentStatus.UNPAID);
        order.setTotalAmount(totalAmount);
        order.setItemCount(itemCount);
        order.setRemark(normalizedNullable(request.remark()));
        copyAddress(address, order);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        order.setVersion(0);
        customerOrderMapper.insert(order);

        for (OrderItem orderItem : orderItems) {
            orderItem.setOrderId(order.getId());
            orderItemMapper.insert(orderItem);
        }
        cartItemMapper.delete(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getSelected, true));
        if (submission != null) {
            submission.setOrderId(order.getId());
            orderSubmissionMapper.updateById(submission);
        }
        return toResponse(order, orderItems);
    }

    @Transactional
    public OrderResponse pay(long userId, long id) {
        paymentService.payImmediately(userId, id);
        return toResponse(requireOwnedOrder(userId, id));
    }

    @Transactional
    public OrderResponse cancel(long userId, long id, OrderReasonRequest request) {
        CustomerOrder order = requireOwnedOrder(userId, id);
        if (!USER_CANCELLABLE_STATUSES.contains(order.getStatus())) {
            throw invalidTransition(order);
        }
        OrderResponse response = cancelOrder(order, request.reason());
        publishStatusChange(response);
        return response;
    }

    public OrderResponse remind(long userId, long id) {
        CustomerOrder order = requireOwnedOrder(userId, id);
        if (!USER_REMINDABLE_STATUSES.contains(order.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "order cannot be reminded now");
        }
        OrderResponse response = toResponse(order);
        notificationPublisher.publish(
                OrderNotificationAudience.ADMIN,
                OrderNotificationType.ORDER_REMINDER,
                response
        );
        return response;
    }

    @Transactional
    public OrderResponse accept(long id) {
        CustomerOrder order = requireOrder(id);
        requireStatus(order, OrderStatus.PENDING_ACCEPTANCE);
        LocalDateTime now = LocalDateTime.now();
        order.setStatus(OrderStatus.PREPARING);
        order.setAcceptedAt(now);
        OrderResponse response = saveTransition(order, now);
        publishStatusChange(response);
        return response;
    }

    @Transactional
    public OrderResponse reject(long id, OrderReasonRequest request) {
        CustomerOrder order = requireOrder(id);
        requireStatus(order, OrderStatus.PENDING_ACCEPTANCE);
        OrderResponse response = cancelOrder(order, request.reason());
        publishStatusChange(response);
        return response;
    }

    @Transactional
    public OrderResponse markReady(long id) {
        return transition(id, OrderStatus.PREPARING, OrderStatus.READY_FOR_DELIVERY, ignored -> {
        });
    }

    @Transactional
    public OrderResponse dispatch(long id) {
        return transition(id, OrderStatus.READY_FOR_DELIVERY, OrderStatus.DELIVERING,
                order -> order.setDispatchedAt(LocalDateTime.now()));
    }

    @Transactional
    public OrderResponse complete(long id) {
        return transition(id, OrderStatus.DELIVERING, OrderStatus.COMPLETED,
                order -> order.setCompletedAt(LocalDateTime.now()));
    }

    private OrderResponse transition(
            long id,
            OrderStatus expected,
            OrderStatus target,
            Consumer<CustomerOrder> changes
    ) {
        CustomerOrder order = requireOrder(id);
        requireStatus(order, expected);
        changes.accept(order);
        order.setStatus(target);
        OrderResponse response = saveTransition(order, LocalDateTime.now());
        publishStatusChange(response);
        return response;
    }

    private OrderResponse cancelOrder(CustomerOrder order, String reason) {
        LocalDateTime now = LocalDateTime.now();
        order.setStatus(OrderStatus.CANCELLED);
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            order.setPaymentStatus(PaymentStatus.REFUNDED);
        }
        order.setCancelReason(reason.trim());
        order.setCancelledAt(now);
        OrderResponse response = saveTransition(order, now);
        paymentService.cancelForOrder(order.getId());
        return response;
    }

    private OrderSubmission reserveSubmission(long userId, String idempotencyKey) {
        if (!StringUtils.hasText(idempotencyKey)) {
            return null;
        }
        String normalizedKey = idempotencyKey.trim();
        OrderSubmission existing = findSubmission(userId, normalizedKey);
        if (existing != null) {
            return requireCompletedSubmission(existing);
        }

        OrderSubmission submission = new OrderSubmission();
        submission.setUserId(userId);
        submission.setIdempotencyKey(normalizedKey);
        submission.setCreatedAt(LocalDateTime.now());
        try {
            orderSubmissionMapper.insert(submission);
            return submission;
        } catch (DuplicateKeyException exception) {
            return requireCompletedSubmission(findSubmissionForUpdate(userId, normalizedKey));
        }
    }

    private OrderSubmission findSubmission(long userId, String idempotencyKey) {
        return orderSubmissionMapper.selectOne(Wrappers.<OrderSubmission>lambdaQuery()
                .eq(OrderSubmission::getUserId, userId)
                .eq(OrderSubmission::getIdempotencyKey, idempotencyKey));
    }

    private OrderSubmission findSubmissionForUpdate(long userId, String idempotencyKey) {
        return orderSubmissionMapper.selectOne(Wrappers.<OrderSubmission>lambdaQuery()
                .eq(OrderSubmission::getUserId, userId)
                .eq(OrderSubmission::getIdempotencyKey, idempotencyKey)
                .last("FOR UPDATE"));
    }

    private OrderSubmission requireCompletedSubmission(OrderSubmission submission) {
        if (submission == null || submission.getOrderId() == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "order submission is in progress");
        }
        return submission;
    }

    private OrderResponse saveTransition(CustomerOrder order, LocalDateTime now) {
        order.setUpdatedAt(now);
        if (customerOrderMapper.updateById(order) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "order was updated concurrently");
        }
        return toResponse(requireOrder(order.getId()));
    }

    private void publishStatusChange(OrderResponse response) {
        notificationPublisher.publish(
                OrderNotificationAudience.BOTH,
                OrderNotificationType.ORDER_STATUS_CHANGED,
                response
        );
    }

    private void requireStatus(CustomerOrder order, OrderStatus expected) {
        if (order.getStatus() != expected) {
            throw invalidTransition(order);
        }
    }

    private BusinessException invalidTransition(CustomerOrder order) {
        return new BusinessException(
                ErrorCode.CONFLICT,
                "order cannot transition from " + order.getStatus()
        );
    }

    private CustomerOrder requireOwnedOrder(long userId, long id) {
        CustomerOrder order = customerOrderMapper.selectOne(
                Wrappers.<CustomerOrder>lambdaQuery()
                        .eq(CustomerOrder::getId, id)
                        .eq(CustomerOrder::getUserId, userId)
        );
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "order not found");
        }
        return order;
    }

    private CustomerOrder requireOrder(long id) {
        CustomerOrder order = customerOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "order not found");
        }
        return order;
    }

    private UserAddress requireOwnedAddress(long userId, long id) {
        UserAddress address = userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getId, id)
                .eq(UserAddress::getUserId, userId));
        if (address == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "address not found");
        }
        return address;
    }

    private OrderItem toOrderItem(CartItem cartItem, ProductSnapshot product) {
        OrderItem item = new OrderItem();
        item.setItemType(cartItem.getItemType());
        item.setItemId(cartItem.getItemId());
        item.setItemName(product.name());
        item.setUnitPrice(product.price());
        item.setQuantity(cartItem.getQuantity());
        item.setLineAmount(product.price().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
        item.setImageUrl(product.imageUrl());
        return item;
    }

    private void copyAddress(UserAddress address, CustomerOrder order) {
        order.setReceiverName(address.getReceiverName());
        order.setPhone(address.getPhone());
        order.setProvince(address.getProvince());
        order.setCity(address.getCity());
        order.setDistrict(address.getDistrict());
        order.setAddressDetail(address.getDetail());
    }

    private PageResponse<OrderSummaryResponse> toPageResponse(IPage<CustomerOrder> page) {
        return new PageResponse<>(
                page.getCurrent(),
                page.getSize(),
                page.getTotal(),
                page.getPages(),
                page.getRecords().stream().map(this::toSummary).toList()
        );
    }

    private OrderSummaryResponse toSummary(CustomerOrder order) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUserId(),
                order.getStatus(),
                order.getPaymentStatus(),
                order.getTotalAmount(),
                order.getItemCount(),
                order.getReceiverName(),
                order.getPhone(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }

    private OrderResponse toResponse(CustomerOrder order) {
        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, order.getId())
                .orderByAsc(OrderItem::getId));
        return toResponse(order, items);
    }

    private OrderResponse toResponse(CustomerOrder order, List<OrderItem> items) {
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUserId(),
                order.getStatus(),
                order.getPaymentStatus(),
                order.getTotalAmount(),
                order.getItemCount(),
                order.getRemark(),
                order.getCancelReason(),
                order.getReceiverName(),
                order.getPhone(),
                order.getProvince(),
                order.getCity(),
                order.getDistrict(),
                order.getAddressDetail(),
                order.getPaidAt(),
                order.getAcceptedAt(),
                order.getDispatchedAt(),
                order.getCompletedAt(),
                order.getCancelledAt(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                items.stream().map(this::toItemResponse).toList()
        );
    }

    private OrderItemResponse toItemResponse(OrderItem item) {
        return new OrderItemResponse(
                item.getId(),
                item.getItemType(),
                item.getItemId(),
                item.getItemName(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLineAmount(),
                item.getImageUrl()
        );
    }

    private String normalizedNullable(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
