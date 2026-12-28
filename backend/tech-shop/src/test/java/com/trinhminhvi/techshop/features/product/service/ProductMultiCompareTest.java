package com.trinhminhvi.techshop.features.product.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.features.brand.dto.response.BrandResponse;
import com.trinhminhvi.techshop.features.brand.entity.Brand;
import com.trinhminhvi.techshop.features.brand.mapper.BrandMapper;
import com.trinhminhvi.techshop.features.category.dto.response.CategoryResponse;
import com.trinhminhvi.techshop.features.category.entity.Category;
import com.trinhminhvi.techshop.features.category.mapper.CategoryMapper;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.entity.ProductSpec;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductSpecRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.product.service.impl.ProductServiceImpl;

@ExtendWith(MockitoExtension.class)
class ProductMultiCompareTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductVariantRepository productVariantRepository;

    @Mock
    private ProductImageRepository productImageRepository;

    @Mock
    private ProductSpecRepository productSpecRepository;

    @Mock
    private BrandMapper brandMapper;

    @Mock
    private CategoryMapper categoryMapper;

    @InjectMocks
    private ProductServiceImpl service;

    @Test
    void rejectsCountOutsideTwoToFour() {
        BadRequestException ex1 = assertThrows(
                BadRequestException.class,
                () -> service.compareProducts(List.of(1))
        );
        assertEquals(ErrorCode.COMPARE_PRODUCT_COUNT_INVALID, ex1.getErrorCode());

        BadRequestException ex5 = assertThrows(
                BadRequestException.class,
                () -> service.compareProducts(List.of(1, 2, 3, 4, 5))
        );
        assertEquals(ErrorCode.COMPARE_PRODUCT_COUNT_INVALID, ex5.getErrorCode());
        verifyNoInteractions(productRepository);
    }

    @Test
    void rejectsDuplicateIds() {
        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> service.compareProducts(List.of(1, 2, 1))
        );
        assertEquals(ErrorCode.DUPLICATE_COMPARE_PRODUCT_ID, ex.getErrorCode());

        ConflictException twoArgEx = assertThrows(
                ConflictException.class,
                () -> service.compareProducts(7, 7)
        );
        assertEquals(ErrorCode.CANNOT_COMPARE_THE_SAME_PRODUCT, twoArgEx.getErrorCode());
    }

    @Test
    void rejectsMissingProductOrDifferentCategory() {
        Product p1 = product(1, 10, "Laptop A");
        when(productRepository.findAllById(List.of(1, 99))).thenReturn(List.of(p1));

        NotFoundException missingEx = assertThrows(
                NotFoundException.class,
                () -> service.compareProducts(List.of(1, 99))
        );
        assertEquals(ErrorCode.PRODUCT_NOT_FOUND, missingEx.getErrorCode());

        Product p2DiffCat = product(2, 20, "Mouse B");
        when(productRepository.findAllById(List.of(1, 2))).thenReturn(List.of(p1, p2DiffCat));

        ConflictException catEx = assertThrows(
                ConflictException.class,
                () -> service.compareProducts(List.of(1, 2))
        );
        assertEquals(ErrorCode.PRODUCTS_MUST_BELONG_TO_THE_SAME_CATEGORY, catEx.getErrorCode());
    }

    @Test
    void batchLoadsFourProductsPreservingOrderAndFillsMissingSpecLabel() {
        Product p1 = product(1, 10, "Laptop 1");
        Product p2 = product(2, 10, "Laptop 2");
        Product p3 = product(3, 10, "Laptop 3");
        Product p4 = product(4, 10, "Laptop 4");

        // Deliberately return products out of order from repository
        List<Integer> requestOrder = List.of(4, 2, 1, 3);
        when(productRepository.findAllById(requestOrder)).thenReturn(List.of(p1, p2, p3, p4));
        when(productImageRepository.findThumbnailsByProductIds(requestOrder)).thenReturn(List.of(
                ProductImage.builder().product(p4).imagePath("/img/4.jpg").isThumbnail(true).build()
        ));
        when(productVariantRepository.findAllByProductIdsWithAttributes(requestOrder)).thenReturn(List.of());
        when(productSpecRepository.findAllByProductIds(requestOrder)).thenReturn(List.of(
                ProductSpec.builder().product(p4).specKey("CPU").specValue("i7-13700H").normalizedValue("I7-13700H").build(),
                ProductSpec.builder().product(p4).specKey("RAM").specValue("16GB").normalizedValue("16 GB").build(),
                ProductSpec.builder().product(p2).specKey("RAM").specValue("32GB").normalizedValue("32 GB").build()
        ));
        when(brandMapper.toBrandResponse(org.mockito.ArgumentMatchers.any())).thenReturn(BrandResponse.builder().build());
        when(categoryMapper.toCategoryResponse(org.mockito.ArgumentMatchers.any())).thenReturn(CategoryResponse.builder().build());

        var result = service.compareProducts(requestOrder);

        assertEquals(List.of("CPU", "RAM"), result.getSpecKeys());
        assertEquals(List.of(4, 2, 1, 3), result.getProducts().stream().map(i -> i.getProductId()).toList());
        assertEquals("/img/4.jpg", result.getProducts().get(0).getThumbnailImagePath());
        assertEquals("/images/products/default.jpg", result.getProducts().get(1).getThumbnailImagePath());
        assertEquals("i7-13700H", result.getProducts().get(0).getSpecValues().get("CPU"));
        assertEquals("Không có dữ liệu", result.getProducts().get(1).getSpecValues().get("CPU"));
        assertEquals("32GB", result.getProducts().get(1).getSpecValues().get("RAM"));
        assertEquals("Không có dữ liệu", result.getProducts().get(2).getSpecValues().get("RAM"));

        verify(productVariantRepository).findAllByProductIdsWithAttributes(requestOrder);
        verify(productSpecRepository).findAllByProductIds(requestOrder);
        verify(productImageRepository).findThumbnailsByProductIds(requestOrder);
    }

    private Product product(Integer id, Integer categoryId, String name) {
        return Product.builder()
                .productId(id)
                .name(name)
                .description(name + " desc")
                .basePrice(BigDecimal.valueOf(20_000_000))
                .brand(Brand.builder().brandId(1).name("ASUS").build())
                .category(Category.builder().categoryId(categoryId).name("Cat").build())
                .build();
    }
}
