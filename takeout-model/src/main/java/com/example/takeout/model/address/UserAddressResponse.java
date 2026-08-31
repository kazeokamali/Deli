package com.example.takeout.model.address;

import java.time.LocalDateTime;

public record UserAddressResponse(
        Long id,
        String label,
        String receiverName,
        String phone,
        String province,
        String city,
        String district,
        String detail,
        Boolean isDefault,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
