package com.custom.takeout.model.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryCreateDTO(
    @NotBlank(message = "Category name is required")
    @Size(max = 50,message = "Category name must not exceed 50 chs")
    String name,

    @NotNull(message = "Sort is required")
    @Min(value = 0,message = "Sort must be at least 0")
    @Max(value = 9999,message = "Sort must not exceed 9999")
    Integer sort)  {
}
