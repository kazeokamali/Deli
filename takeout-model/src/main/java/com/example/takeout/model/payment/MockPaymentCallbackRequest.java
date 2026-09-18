package com.example.takeout.model.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record MockPaymentCallbackRequest(
        @NotBlank @Size(max = 32) String paymentNumber,
        @NotBlank @Size(max = 64) String providerTransactionId,
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2)
        BigDecimal amount
) {
}
