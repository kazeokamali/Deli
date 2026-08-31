package com.example.takeout.model.cart;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(
        List<CartItemResponse> items,
        int totalQuantity,
        int selectedQuantity,
        BigDecimal selectedAmount
) {
}
