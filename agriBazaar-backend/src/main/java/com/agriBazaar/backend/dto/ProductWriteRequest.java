package com.agriBazaar.backend.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ProductWriteRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String description,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull @Min(0) Integer stock,
        @Size(max = 255) String imageUrl,
        Long expectedVersion) {}
