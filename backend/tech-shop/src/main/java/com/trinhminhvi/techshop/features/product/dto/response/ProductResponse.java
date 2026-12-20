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
public class ProductResponse {
    private Integer productId;
    private String name;
    private BigDecimal basePrice;
    
    @Builder.Default
    private String thumbnailImagePath = "/images/products/default.jpg";
}
