package com.example.takeout.model.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrderReasonRequest(
        @NotBlank(message = "reason must not be blank")
        @Size(max = 255, message = "reason length must be less than 255")
        String reason
) {
}
