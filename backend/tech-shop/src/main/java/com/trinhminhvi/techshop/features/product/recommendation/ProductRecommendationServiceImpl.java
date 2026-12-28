package com.trinhminhvi.techshop.features.product.recommendation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.features.product.dto.response.ProductResponse;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.entity.ProductSpec;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductSpecRepository;

import lombok.RequiredArgsConstructor;

/**
 * Deterministic baseline recommender based on category, brand, normalized specs,
 * and price proximity, with automatic fallback to active in-stock products.
 */
@Service
@RequiredArgsConstructor
public class ProductRecommendationServiceImpl implements ProductRecommendationService {

    public static final int DEFAULT_LIMIT = 8;
    public static final int MAX_LIMIT = 20;

    private static final int SCORE_SAME_CATEGORY = 50;
    private static final int SCORE_SAME_BRAND = 30;
    private static final int SCORE_MATCHING_SPEC = 10;
    private static final int SCORE_SIMILAR_PRICE = 10;
    private static final BigDecimal PRICE_PROXIMITY_RATIO = new BigDecimal("0.30");
    private static final String DEFAULT_THUMBNAIL = "/images/products/default.jpg";

    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final ProductSpecRepository productSpecRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getDetailRecommendations(Integer productId, Integer limit) {
        int effectiveLimit = normalizeLimit(limit);

        Product target = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.PRODUCT_NOT_FOUND));
        if (!Boolean.TRUE.equals(target.getIsActive())) {
            throw new NotFoundException(ErrorCode.PRODUCT_NOT_FOUND);
        }

        List<Product> candidates = productRepository.findActiveInStockProducts().stream()
                .filter(p -> !p.getProductId().equals(productId))
                .toList();
        if (candidates.isEmpty()) {
            return List.of();
        }

        List<Integer> specQueryIds = new ArrayList<>(candidates.size() + 1);
        specQueryIds.add(productId);
        candidates.forEach(c -> specQueryIds.add(c.getProductId()));

        Map<Integer, Set<String>> specSignaturesByProduct = new HashMap<>();
        for (ProductSpec spec : productSpecRepository.findAllByProductIds(specQueryIds)) {
            String signature = spec.getSpecKey() + "=" + spec.getNormalizedValue();
            specSignaturesByProduct
                    .computeIfAbsent(spec.getProduct().getProductId(), ignored -> new HashSet<>())
                    .add(signature);
        }

        Set<String> targetSpecs = specSignaturesByProduct.getOrDefault(productId, Set.of());

        List<Product> ranked = candidates.stream()
                .map(candidate -> new ScoredProduct(
                        candidate,
                        score(target, candidate, targetSpecs,
                                specSignaturesByProduct.getOrDefault(candidate.getProductId(), Set.of()))))
                .sorted(Comparator
                        .comparingInt(ScoredProduct::score).reversed()
                        .thenComparing(sp -> sp.product().getProductId(), Comparator.reverseOrder()))
                .limit(effectiveLimit)
                .map(ScoredProduct::product)
                .toList();

        return toResponses(ranked);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getHomeRecommendations(Integer limit) {
        int effectiveLimit = normalizeLimit(limit);
        List<Product> products = productRepository.findActiveInStockProducts().stream()
                .limit(effectiveLimit)
                .toList();
        return toResponses(products);
    }

    private int score(Product target, Product candidate, Set<String> targetSpecs, Set<String> candidateSpecs) {
        int total = 0;

        if (target.getCategory() != null && candidate.getCategory() != null
                && target.getCategory().getCategoryId().equals(candidate.getCategory().getCategoryId())) {
            total += SCORE_SAME_CATEGORY;
        }

        if (target.getBrand() != null && candidate.getBrand() != null
                && target.getBrand().getBrandId().equals(candidate.getBrand().getBrandId())) {
            total += SCORE_SAME_BRAND;
        }

        if (!targetSpecs.isEmpty() && !candidateSpecs.isEmpty()) {
            for (String specSig : targetSpecs) {
                if (candidateSpecs.contains(specSig)) {
                    total += SCORE_MATCHING_SPEC;
                }
            }
        }

        if (isWithinPriceProximity(target.getBasePrice(), candidate.getBasePrice())) {
            total += SCORE_SIMILAR_PRICE;
        }

        return total;
    }

    private boolean isWithinPriceProximity(BigDecimal targetPrice, BigDecimal candidatePrice) {
        if (targetPrice == null || candidatePrice == null || targetPrice.signum() <= 0) {
            return false;
        }
        BigDecimal delta = targetPrice.subtract(candidatePrice).abs();
        BigDecimal maxDelta = targetPrice.multiply(PRICE_PROXIMITY_RATIO);
        return delta.compareTo(maxDelta) <= 0;
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private List<ProductResponse> toResponses(List<Product> products) {
        if (products.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = products.stream().map(Product::getProductId).toList();
        Map<Integer, String> thumbnails = new HashMap<>();
        for (ProductImage image : productImageRepository.findThumbnailsByProductIds(ids)) {
            thumbnails.putIfAbsent(image.getProduct().getProductId(), image.getImagePath());
        }
        return products.stream()
                .map(p -> ProductResponse.builder()
                        .productId(p.getProductId())
                        .name(p.getName())
                        .basePrice(p.getBasePrice())
                        .thumbnailImagePath(thumbnails.getOrDefault(p.getProductId(), DEFAULT_THUMBNAIL))
                        .build())
                .toList();
    }

    private record ScoredProduct(Product product, int score) {
    }
}
