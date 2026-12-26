package com.trinhminhvi.techshop.features.product.dto.request;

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
@AllArgsConstructor
@NoArgsConstructor
public class GetProductsRequest {
    @Builder.Default
    private Integer pageNum = 1;

    @Builder.Default
    private Integer pageSize = 5;

    @Builder.Default
    private String sortBy = "productId";

    @Builder.Default
    private String sortDir = "ASC";

    private String search;

    @Builder.Default
    private BigDecimal minPrice = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal maxPrice = BigDecimal.valueOf(Long.MAX_VALUE);

    private Integer brandId;

    private Integer categoryId;

    // Normalized specification filters (OR within same key, AND across keys)
    private List<String> cpu;
    private List<String> ram;
    private List<String> gpu;
    private List<String> screen;
    private List<String> storage;
    // Generic spec filter format: KEY:val1,val2 (repeatable)
    private List<String> spec;

    // Chỉ Admin sử dụng
    private Boolean isActive;
}
