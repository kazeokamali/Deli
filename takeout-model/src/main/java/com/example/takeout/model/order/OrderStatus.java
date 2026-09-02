package com.example.takeout.model.order;

public enum OrderStatus {
    PENDING_PAYMENT,
    PENDING_ACCEPTANCE,
    PREPARING,
    READY_FOR_DELIVERY,
    DELIVERING,
    COMPLETED,
    CANCELLED
}
