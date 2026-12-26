package com.trinhminhvi.techshop.features.product.spec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.features.product.dto.request.GetProductsRequest;
import com.trinhminhvi.techshop.features.product.dto.request.ProductSpecRequest;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductSpec;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductSpecRepository;
import com.trinhminhvi.techshop.features.product.service.impl.ProductServiceImpl;

@ExtendWith(MockitoExtension.class)
class ProductSpecFilterTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductSpecRepository productSpecRepository;

    @InjectMocks
    private ProductServiceImpl productService;

    @Test
    void parseSpecFiltersGroupsOrValuesAndDeduplicates() {
        GetProductsRequest request = GetProductsRequest.builder()
                .ram(List.of("16gb, 32 GB", "16 GB"))
                .gpu(List.of("RTX 4060"))
                .spec(List.of("storage:512GB,1TB", "malformed_without_colon", ":missingKey"))
                .build();

        Map<String, List<ProductSpecNormalizer.NormalizedSpec>> parsed =
                ProductSpecification.parseSpecFilters(request);

        assertEquals(3, parsed.size());
        assertEquals(2, parsed.get("RAM").size());
        assertEquals("16 GB", parsed.get("RAM").get(0).normalizedValue());
        assertEquals("32 GB", parsed.get("RAM").get(1).normalizedValue());
        assertEquals(1, parsed.get("GPU").size());
        assertEquals("RTX 4060", parsed.get("GPU").get(0).normalizedValue());
        assertEquals(2, parsed.get("STORAGE").size());
        assertEquals("512 GB", parsed.get("STORAGE").get(0).normalizedValue());
        assertEquals("1024 GB", parsed.get("STORAGE").get(1).normalizedValue());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getAllProductForCustomerUsesSpecificationWhenSpecFilterProvided() {
        GetProductsRequest request = GetProductsRequest.builder()
                .pageNum(1)
                .pageSize(10)
                .ram(List.of("16GB", "32GB"))
                .gpu(List.of("RTX 4060"))
                .build();
        PageRequest pageable = PageRequest.of(0, 10);

        when(productRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        var response = productService.getAllProductForCustomer(pageable, request);

        assertEquals(0L, response.getTotalElements());
        assertTrue(response.getItems().isEmpty());
        verify(productRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void getAllProductForCustomerUsesSearchQueryWhenNoSpecFilter() {
        GetProductsRequest request = GetProductsRequest.builder()
                .pageNum(1)
                .pageSize(10)
                .search("rog")
                .build();
        PageRequest pageable = PageRequest.of(0, 10);

        when(productRepository.searchProduct(
                eq("rog"),
                eq(BigDecimal.ZERO),
                eq(BigDecimal.valueOf(Long.MAX_VALUE)),
                eq(null),
                eq((Set<Integer>) null),
                eq(true),
                eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        productService.getAllProductForCustomer(pageable, request);

        verify(productRepository).searchProduct(
                eq("rog"),
                eq(BigDecimal.ZERO),
                eq(BigDecimal.valueOf(Long.MAX_VALUE)),
                eq(null),
                eq((Set<Integer>) null),
                eq(true),
                eq(pageable));
    }

    @Test
    @SuppressWarnings("unchecked")
    void saveProductSpecsNormalizesAndDeduplicatesEntries() {
        Product product = Product.builder().productId(42).build();
        List<ProductSpecRequest> specs = List.of(
                ProductSpecRequest.builder().key("ram").value("16gb").build(),
                ProductSpecRequest.builder().key("bộ nhớ").value("16 GB").build(),
                ProductSpecRequest.builder().key("storage").value("1TB").build()
        );

        ReflectionTestUtils.invokeMethod(productService, "saveProductSpecs", product, specs);

        ArgumentCaptor<List<ProductSpec>> captor = ArgumentCaptor.forClass(List.class);
        verify(productSpecRepository).saveAll(captor.capture());

        List<ProductSpec> saved = captor.getValue();
        assertEquals(2, saved.size());
        assertEquals("RAM", saved.get(0).getSpecKey());
        assertEquals("16 GB", saved.get(0).getNormalizedValue());
        assertEquals("STORAGE", saved.get(1).getSpecKey());
        assertEquals(new BigDecimal("1024.00"), saved.get(1).getNumericValue());
    }

    @Test
    void saveProductSpecsRejectsInvalidUnitWithoutPersisting() {
        Product product = Product.builder().productId(42).build();
        List<ProductSpecRequest> specs = List.of(
                ProductSpecRequest.builder().key("RAM").value("16 KG").build()
        );

        assertThrows(
                BadRequestException.class,
                () -> ReflectionTestUtils.invokeMethod(productService, "saveProductSpecs", product, specs)
        );
        verifyNoInteractions(productSpecRepository);
    }

    @Test
    void parseSpecFiltersReturnsEmptyMapWhenNoSpecsProvided() {
        GetProductsRequest request = GetProductsRequest.builder().build();
        assertTrue(ProductSpecification.parseSpecFilters(request).isEmpty());
        assertFalse(ProductSpecification.parseSpecFilters(
                GetProductsRequest.builder().cpu(List.of("i7")).build()).isEmpty());
    }
}
