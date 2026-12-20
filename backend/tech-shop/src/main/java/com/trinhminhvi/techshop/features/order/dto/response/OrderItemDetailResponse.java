package com.trinhminhvi.techshop.features.order.dto.response;

import java.math.BigDecimal;
import java.util.List;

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
public class OrderItemDetailResponse {

    private Integer productId;

    private String productName;

    private String thumbnail;

    private String sku;

    private Integer quantity;

    private BigDecimal price;

    private List<VariantAttributeResponse> attributes;

}
