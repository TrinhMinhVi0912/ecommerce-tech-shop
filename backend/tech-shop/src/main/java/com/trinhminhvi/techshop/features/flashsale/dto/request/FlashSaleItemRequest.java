package com.trinhminhvi.techshop.features.flashsale.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlashSaleItemRequest {

    @NotNull(message = "Variant ID is required")
    private Integer variantId;

    @NotNull(message = "Sale price is required")
    @DecimalMin(value = "0", inclusive = false, message = "Sale price must be greater than zero")
    private BigDecimal salePrice;

    @NotNull(message = "Quota is required")
    @Min(value = 1, message = "Quota must be at least 1")
    private Integer quota;
}
