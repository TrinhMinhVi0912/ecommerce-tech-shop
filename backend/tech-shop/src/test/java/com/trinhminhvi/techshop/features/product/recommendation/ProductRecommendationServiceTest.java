package com.trinhminhvi.techshop.features.product.recommendation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.features.brand.entity.Brand;
import com.trinhminhvi.techshop.features.category.entity.Category;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.entity.ProductSpec;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductSpecRepository;

@ExtendWith(MockitoExtension.class)
class ProductRecommendationServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductImageRepository productImageRepository;

    @Mock
    private ProductSpecRepository productSpecRepository;

    @InjectMocks
    private ProductRecommendationServiceImpl service;

    @Test
    void rejectsMissingOrInactiveTargetProduct() {
        when(productRepository.findById(99)).thenReturn(Optional.empty());
        NotFoundException missingEx = assertThrows(
                NotFoundException.class,
                () -> service.getDetailRecommendations(99, 8)
        );
        assertEquals(ErrorCode.PRODUCT_NOT_FOUND, missingEx.getErrorCode());

        Product inactive = product(2, 10, 1, 20_000_000L, false);
        when(productRepository.findById(2)).thenReturn(Optional.of(inactive));
        NotFoundException inactiveEx = assertThrows(
                NotFoundException.class,
                () -> service.getDetailRecommendations(2, 8)
        );
        assertEquals(ErrorCode.PRODUCT_NOT_FOUND, inactiveEx.getErrorCode());
    }

    @Test
    void ranksByCategoryBrandSpecsAndPriceAndFallsBackToRemainingInStock() {
        Product target = product(1, 10, 1, 20_000_000L, true);
        Product bestMatch = product(2, 10, 1, 21_000_000L, true);   // cat+brand+spec+price = 100
        Product sameCat = product(3, 10, 2, 35_000_000L, true);     // cat = 50
        Product fallback = product(4, 99, 99, 5_000_000L, true);    // 0 (fallback)

        when(productRepository.findById(1)).thenReturn(Optional.of(target));
        when(productRepository.findActiveInStockProducts()).thenReturn(List.of(target, fallback, sameCat, bestMatch));
        when(productSpecRepository.findAllByProductIds(anyList())).thenReturn(List.of(
                ProductSpec.builder().product(target).specKey("RAM").normalizedValue("16 GB").build(),
                ProductSpec.builder().product(bestMatch).specKey("RAM").normalizedValue("16 GB").build()
        ));
        when(productImageRepository.findThumbnailsByProductIds(anyList())).thenReturn(List.of(
                ProductImage.builder().product(bestMatch).imagePath("/img/2.jpg").isThumbnail(true).build()
        ));

        var results = service.getDetailRecommendations(1, 8);

        assertEquals(List.of(2, 3, 4), results.stream().map(r -> r.getProductId()).toList());
        assertEquals("/img/2.jpg", results.get(0).getThumbnailImagePath());
        assertEquals("/images/products/default.jpg", results.get(1).getThumbnailImagePath());
    }

    @Test
    void homeRecommendationsReturnActiveInStockAndRespectLimit() {
        Product p1 = product(10, 1, 1, 10_000_000L, true);
        Product p2 = product(9, 1, 1, 12_000_000L, true);
        Product p3 = product(8, 1, 1, 15_000_000L, true);
        when(productRepository.findActiveInStockProducts()).thenReturn(List.of(p1, p2, p3));
        when(productImageRepository.findThumbnailsByProductIds(anyList())).thenReturn(List.of());

        var results = service.getHomeRecommendations(2);

        assertEquals(2, results.size());
        assertEquals(List.of(10, 9), results.stream().map(r -> r.getProductId()).toList());

        when(productRepository.findActiveInStockProducts()).thenReturn(List.of());
        assertTrue(service.getHomeRecommendations(0).isEmpty());
    }

    private Product product(Integer id, Integer catId, Integer brandId, long price, boolean active) {
        return Product.builder()
                .productId(id)
                .name("Product " + id)
                .basePrice(BigDecimal.valueOf(price))
                .isActive(active)
                .category(Category.builder().categoryId(catId).name("Cat " + catId).build())
                .brand(Brand.builder().brandId(brandId).name("Brand " + brandId).build())
                .build();
    }
}
