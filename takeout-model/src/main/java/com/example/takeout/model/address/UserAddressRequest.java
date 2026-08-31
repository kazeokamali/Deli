package com.example.takeout.model.address;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserAddressRequest(
        @Size(max = 16, message = "address label length must be less than 16")
        String label,

        @NotBlank(message = "receiver name must not be blank")
        @Size(max = 32, message = "receiver name length must be less than 32")
        String receiverName,

        @NotBlank(message = "phone must not be blank")
        @Pattern(
                regexp = "^[0-9+ -]{6,20}$",
                message = "phone format is invalid"
        )
        String phone,

        @NotBlank(message = "province must not be blank")
        @Size(max = 32, message = "province length must be less than 32")
        String province,

        @NotBlank(message = "city must not be blank")
        @Size(max = 32, message = "city length must be less than 32")
        String city,

        @NotBlank(message = "district must not be blank")
        @Size(max = 32, message = "district length must be less than 32")
        String district,

        @NotBlank(message = "address detail must not be blank")
        @Size(max = 128, message = "address detail length must be less than 128")
        String detail,

        @NotNull(message = "default flag must not be null")
        Boolean isDefault
) {
}
