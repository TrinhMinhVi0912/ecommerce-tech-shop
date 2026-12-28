package com.trinhminhvi.techshop.features.product.search;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.features.product.dto.response.SearchSuggestionsResponse;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductSpecRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductSearchServiceImpl implements ProductSearchService {

    public static final int MAX_PRODUCT_SUGGESTIONS = 8;
    public static final int MAX_BRAND_SUGGESTIONS = 5;
    public static final int MAX_CATEGORY_SUGGESTIONS = 5;
    private static final String DEFAULT_THUMBNAIL = "/images/products/default.jpg";

    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final ProductSpecRepository productSpecRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;

    @Override
    @Transactional(readOnly = true)
    public SearchSuggestionsResponse getSuggestions(String rawQuery) {
        String sanitized = VietnameseTextNormalizer.sanitizeQuery(rawQuery);
        String normalizedQuery = VietnameseTextNormalizer.normalizeForMatch(sanitized);

        if (normalizedQuery.isEmpty()) {
            return SearchSuggestionsResponse.builder()
                    .query(sanitized)
                    .products(List.of())
                    .brands(List.of())
                    .categories(List.of())
                    .facets(getFacets(null))
                    .build();
        }

        List<ProductRepository.ProductSearchRow> matchedProducts = productRepository.findActiveForSearch()
                .stream()
                .filter(p -> VietnameseTextNormalizer.matchesNormalized(p.getName(), normalizedQuery))
                .limit(MAX_PRODUCT_SUGGESTIONS)
                .toList();

        Map<Integer, String> thumbnails = loadThumbnails(matchedProducts);

        List<SearchSuggestionsResponse.ProductSuggestion> productSuggestions = matchedProducts.stream()
                .map(p -> SearchSuggestionsResponse.ProductSuggestion.builder()
                        .productId(p.getProductId())
                        .name(p.getName())
                        .basePrice(p.getBasePrice())
                        .thumbnailImagePath(thumbnails.getOrDefault(p.getProductId(), DEFAULT_THUMBNAIL))
                        .build())
                .toList();

        List<SearchSuggestionsResponse.SimpleSuggestion> brandSuggestions = brandRepository.findAll()
                .stream()
                .filter(b -> VietnameseTextNormalizer.matchesNormalized(b.getName(), normalizedQuery))
                .limit(MAX_BRAND_SUGGESTIONS)
                .map(b -> SearchSuggestionsResponse.SimpleSuggestion.builder()
                        .id(b.getBrandId())
                        .name(b.getName())
                        .build())
                .toList();

        List<SearchSuggestionsResponse.SimpleSuggestion> categorySuggestions = categoryRepository.findAll()
                .stream()
                .filter(c -> VietnameseTextNormalizer.matchesNormalized(c.getName(), normalizedQuery))
                .limit(MAX_CATEGORY_SUGGESTIONS)
                .map(c -> SearchSuggestionsResponse.SimpleSuggestion.builder()
                        .id(c.getCategoryId())
                        .name(c.getName())
                        .build())
                .toList();

        return SearchSuggestionsResponse.builder()
                .query(sanitized)
                .products(productSuggestions)
                .brands(brandSuggestions)
                .categories(categorySuggestions)
                .facets(getFacets(null))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<SearchSuggestionsResponse.FacetValue>> getFacets(Integer categoryId) {
        Set<Integer> categoryIds = null;
        if (categoryId != null) {
            List<Integer> ids = categoryRepository.findAllCategoryIdsByParentId(categoryId);
            categoryIds = ids.isEmpty() ? Set.of(categoryId) : new HashSet<>(ids);
        }

        List<ProductSpecRepository.SpecFacetRow> rows = productSpecRepository.findActiveSpecFacets(categoryIds);
        Map<String, List<SearchSuggestionsResponse.FacetValue>> facets = new LinkedHashMap<>();
        for (ProductSpecRepository.SpecFacetRow row : rows) {
            facets.computeIfAbsent(row.getSpecKey(), ignored -> new ArrayList<>())
                    .add(SearchSuggestionsResponse.FacetValue.builder()
                            .value(row.getSpecValue())
                            .normalizedValue(row.getNormalizedValue())
                            .count(row.getProductCount())
                            .build());
        }
        return facets;
    }

    private Map<Integer, String> loadThumbnails(List<ProductRepository.ProductSearchRow> products) {
        if (products.isEmpty()) {
            return Map.of();
        }
        List<Integer> ids = products.stream().map(ProductRepository.ProductSearchRow::getProductId).toList();
        Map<Integer, String> thumbnails = new HashMap<>();
        for (ProductImage image : productImageRepository.findThumbnailsByProductIds(ids)) {
            thumbnails.putIfAbsent(image.getProduct().getProductId(), image.getImagePath());
        }
        return thumbnails;
    }
}
