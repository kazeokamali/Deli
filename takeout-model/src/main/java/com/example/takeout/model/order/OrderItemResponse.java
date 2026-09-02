package com.example.takeout.model.order;

import com.example.takeout.model.cart.CartItemType;
import java.math.BigDecimal;

public record OrderItemResponse(
        Long id,
        CartItemType itemType,
        Long itemId,
        String itemName,
        BigDecimal unitPrice,
        Integer quantity,
        BigDecimal lineAmount,
        String imageUrl
) {
}
