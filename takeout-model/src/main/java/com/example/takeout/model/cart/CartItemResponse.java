package com.example.takeout.model.cart;

import java.math.BigDecimal;

public record CartItemResponse(
        Long id,
        CartItemType itemType,
        Long itemId,
        String itemName,
        BigDecimal unitPrice,
        String imageUrl,
        Integer quantity,
        Boolean selected,
        BigDecimal lineAmount
) {
}
