package com.example.takeout.model.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record OrderCreateRequest(
        @NotNull(message = "address id must not be null")
        @Positive(message = "address id must be positive")
        Long addressId,

        @Size(max = 255, message = "remark length must be less than 255")
        String remark
) {
}
