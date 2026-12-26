package com.trinhminhvi.techshop.features.product.dto.response;

import java.math.BigDecimal;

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
public class ProductSpecResponse {
    private String specKey;
    private String specValue;
    private String normalizedValue;
    private BigDecimal numericValue;
    private String unit;
}
