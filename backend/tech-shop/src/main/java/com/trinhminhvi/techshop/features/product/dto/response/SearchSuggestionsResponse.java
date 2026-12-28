package com.trinhminhvi.techshop.features.product.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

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
public class SearchSuggestionsResponse {
    private String query;
    private List<ProductSuggestion> products;
    private List<SimpleSuggestion> brands;
    private List<SimpleSuggestion> categories;
    private Map<String, List<FacetValue>> facets;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductSuggestion {
        private Integer productId;
        private String name;
        private BigDecimal basePrice;
        private String thumbnailImagePath;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SimpleSuggestion {
        private Integer id;
        private String name;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FacetValue {
        private String value;
        private String normalizedValue;
        private long count;
    }
}
