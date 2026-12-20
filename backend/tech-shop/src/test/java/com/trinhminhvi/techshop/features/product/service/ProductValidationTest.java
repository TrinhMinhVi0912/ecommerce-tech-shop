package com.trinhminhvi.techshop.features.product.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.features.product.dto.request.CreateProductRequest;
import com.trinhminhvi.techshop.features.product.dto.request.CreateVariantAttributeRequest;
import com.trinhminhvi.techshop.features.product.dto.request.CreateVariantRequest;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.service.impl.ProductServiceImpl;

@ExtendWith(MockitoExtension.class)
class ProductValidationTest {
    @Mock private ProductRepository products;
    @Mock private BrandRepository brands;
    @Mock private CategoryRepository categories;
    @InjectMocks private ProductServiceImpl service;

    private CreateProductRequest request;

    @BeforeEach
    void setUp() {
        when(brands.existsById(1)).thenReturn(true);
        when(categories.existsById(2)).thenReturn(true);
        var attribute = CreateVariantAttributeRequest.builder().attributeName("RAM").attributeValue("16GB").build();
        var variant = CreateVariantRequest.builder().price(BigDecimal.TEN).stock(1).attributes(List.of(attribute)).build();
        request = CreateProductRequest.builder().name("Laptop").description("Example")
                .basePrice(BigDecimal.TEN).brandId(1).categoryId(2).thumbnailIndex(0)
                .variants(List.of(variant)).build();
    }

    static Stream<Arguments> invalidRules() {
        return Stream.of(
                Arguments.of("baseZero", "Base price must be greater than zero."),
                Arguments.of("baseNegative", "Base price must be greater than zero."),
                Arguments.of("noVariants", "Product must have at least one variant."),
                Arguments.of("variantZeroPrice", "Variant price must be greater than zero."),
                Arguments.of("negativeStock", "Variant stock cannot be negative."),
                Arguments.of("noAttributes", "Variant must have at least one attribute."),
                Arguments.of("badThumbnail", "Invalid thumbnail index."),
                Arguments.of("tooFewImages", "Product must have from 2 to 7 images."));
    }

    @ParameterizedTest
    @MethodSource("invalidRules")
    void createRejectsInvalidBusinessValues(String rule, String message) {
        var variant = request.getVariants().get(0);
        switch (rule) {
            case "baseZero" -> request.setBasePrice(BigDecimal.ZERO);
            case "baseNegative" -> request.setBasePrice(BigDecimal.valueOf(-1));
            case "noVariants" -> request.setVariants(List.of());
            case "variantZeroPrice" -> variant.setPrice(BigDecimal.ZERO);
            case "negativeStock" -> variant.setStock(-1);
            case "noAttributes" -> variant.setAttributes(List.of());
            case "badThumbnail" -> request.setThumbnailIndex(2);
            case "tooFewImages" -> { }
            default -> throw new IllegalArgumentException(rule);
        }
        var image = new MockMultipartFile("images", "sample.png", "image/png", new byte[] {1});
        List<MultipartFile> images = rule.equals("tooFewImages") ? List.of(image) : List.of(image, image);
        var error = assertThrows(RuntimeException.class, () -> service.createProduct(request, images));
        assertEquals(message, error.getMessage());
        verify(products, never()).save(any());
    }
}
