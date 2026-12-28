package com.trinhminhvi.techshop.features.product.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.trinhminhvi.techshop.features.brand.dto.response.BrandResponse;
import com.trinhminhvi.techshop.features.category.dto.response.CategoryResponse;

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
public class CompareItemResponse {

    private Integer productId;

    private String name;

    private String description;

    private BigDecimal basePrice;

    private BrandResponse brandResponse;

    private CategoryResponse categoryResponse;

    private String thumbnailImagePath;

    private List<ProductVariantResponse> variants;

    private List<ProductSpecResponse> specs;

    private Map<String, String> specValues;

}
