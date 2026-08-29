package com.example.takeout.model.catalog;

import java.math.BigDecimal;

public record SetMealDishItemResponse(
        Long dishId,
        String dishName,
        BigDecimal dishPrice,
        Integer quantity
) {
}
