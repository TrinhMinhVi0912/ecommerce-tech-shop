package com.trinhminhvi.techshop.features.product.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.brand.mapper.BrandMapper;
import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.category.mapper.CategoryMapper;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.features.product.dto.request.UpdateProductRequest;
import com.trinhminhvi.techshop.features.product.dto.request.UpdateVariantRequest;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.mapper.ProductImageMapper;
import com.trinhminhvi.techshop.features.product.mapper.ProductMapper;
import com.trinhminhvi.techshop.features.product.mapper.ProductVariantMapper;
import com.trinhminhvi.techshop.features.product.repository.AttributeRepository;
import com.trinhminhvi.techshop.features.product.repository.AttributeValueRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.product.repository.VariantAttributeRepository;
import com.trinhminhvi.techshop.features.product.service.impl.ProductServiceImpl;
import com.trinhminhvi.techshop.features.review.repository.ReviewRepository;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class ProductImageOwnershipTest {
    @Mock private ProductRepository products;
    @Mock private VariantAttributeRepository variantAttributes;
    @Mock private ProductVariantRepository variants;
    @Mock private ProductImageRepository images;
    @Mock private AttributeRepository attributes;
    @Mock private AttributeValueRepository attributeValues;
    @Mock private BrandRepository brands;
    @Mock private CategoryRepository categories;
    @Mock private UserRepository users;
    @Mock private ReviewRepository reviews;
    @Mock private ProductMapper productMapper;
    @Mock private BrandMapper brandMapper;
    @Mock private CategoryMapper categoryMapper;
    @Mock private ProductVariantMapper variantMapper;
    @Mock private ProductImageMapper imageMapper;
    @InjectMocks private ProductServiceImpl service;

    private UpdateProductRequest request(List<String> existingImages, String thumbnail) {
        return UpdateProductRequest.builder()
                .name("Laptop")
                .description("Updated laptop")
                .basePrice(BigDecimal.valueOf(100))
                .brandId(1)
                .categoryId(2)
                .existingImages(existingImages)
                .thumbnail(thumbnail)
                .variants(List.of(UpdateVariantRequest.builder()
                        .price(BigDecimal.valueOf(100)).stock(2).build()))
                .build();
    }

    private void allowPreImageValidation() {
        when(products.existsByNameIgnoreCaseAndProductIdNot("Laptop", 7)).thenReturn(false);
        when(brands.existsById(1)).thenReturn(true);
        when(categories.existsById(2)).thenReturn(true);
    }

    @Test
    void rejectsDuplicateExistingImagePaths() {
        allowPreImageValidation();

        var error = assertThrows(RuntimeException.class,
                () -> service.updateProduct(7,
                        request(List.of("/images/one.jpg", "/images/one.jpg"), "/images/one.jpg"), List.of()));

        assertEquals("Duplicate existing images.", error.getMessage());
        verify(products, never()).findById(7);
        verifyNoInteractions(images);
    }

    @Test
    void rejectsImagePathThatDoesNotBelongToProduct() {
        allowPreImageValidation();
        var product = Product.builder().productId(7).build();
        when(products.findById(7)).thenReturn(Optional.of(product));
        when(images.findAllByProduct(product)).thenReturn(List.of(
                ProductImage.builder().imagePath("/images/one.jpg").build()));

        var error = assertThrows(RuntimeException.class,
                () -> service.updateProduct(7,
                        request(List.of("/images/one.jpg", "/images/foreign.jpg"), "/images/one.jpg"), List.of()));

        assertEquals("Existing image does not belong to product.", error.getMessage());
        verify(products, never()).save(product);
        verify(images, never()).delete(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsThumbnailNotIncludedInRetainedImages() {
        allowPreImageValidation();

        var error = assertThrows(RuntimeException.class,
                () -> service.updateProduct(7,
                        request(List.of("/images/one.jpg", "/images/two.jpg"), "/images/removed.jpg"), List.of()));

        assertEquals("Invalid thumbnail.", error.getMessage());
        verify(products, never()).findById(7);
        verifyNoInteractions(images);
    }

    @Test
    void rejectsMoreThanSevenImagesBeforeLoadingProduct() {
        allowPreImageValidation();
        var retained = List.of("/images/1.jpg", "/images/2.jpg", "/images/3.jpg", "/images/4.jpg",
                "/images/5.jpg", "/images/6.jpg", "/images/7.jpg", "/images/8.jpg");

        var error = assertThrows(RuntimeException.class,
                () -> service.updateProduct(7, request(retained, retained.get(0)), List.of()));

        assertEquals("Product must have from 2 to 7 images.", error.getMessage());
        verify(products, never()).findById(7);
        verifyNoInteractions(images);
    }
}
