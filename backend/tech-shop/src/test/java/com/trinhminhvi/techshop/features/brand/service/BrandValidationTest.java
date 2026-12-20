package com.trinhminhvi.techshop.features.brand.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.brand.dto.request.CreateBrandRequest;
import com.trinhminhvi.techshop.features.brand.dto.request.UpdateBrandRequest;
import com.trinhminhvi.techshop.features.brand.entity.Brand;
import com.trinhminhvi.techshop.features.brand.mapper.BrandMapper;
import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.brand.service.impl.BrandServiceImpl;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class BrandValidationTest {
    @Mock private BrandRepository brands;
    @Mock private ProductRepository products;
    @Mock private BrandMapper mapper;
    @InjectMocks private BrandServiceImpl service;

    @Test
    void createRejectsDuplicateTrimmedName() {
        when(brands.existsByNameIgnoreCaseTrim("Dell")).thenReturn(true);
        var error = assertThrows(RuntimeException.class,
                () -> service.createBrand(CreateBrandRequest.builder().name("  Dell  ").build()));
        assertEquals("Brand name already exists.", error.getMessage());
        verify(brands, never()).save(any());
    }

    @Test
    void updateRejectsAnotherBrandsName() {
        when(brands.findById(1)).thenReturn(Optional.of(Brand.builder().brandId(1).build()));
        when(brands.existsByNameIgnoreCaseTrimAndBrandIdNot("Dell", 1)).thenReturn(true);
        var error = assertThrows(RuntimeException.class,
                () -> service.updateBrand(1, UpdateBrandRequest.builder().name(" Dell ").build()));
        assertEquals("Brand name already exists.", error.getMessage());
        verify(brands, never()).save(any());
    }

    @Test
    void deleteRejectsBrandWithProducts() {
        when(brands.findById(1)).thenReturn(Optional.of(Brand.builder().brandId(1).build()));
        when(products.existsByBrandBrandId(1)).thenReturn(true);
        var error = assertThrows(RuntimeException.class, () -> service.deleteBrand(1));
        assertEquals("Brand contains products. Cannot delete.", error.getMessage());
        verify(brands, never()).delete(any());
    }

    @Test
    void deleteRemovesUnusedBrand() {
        var brand = Brand.builder().brandId(1).build();
        when(brands.findById(1)).thenReturn(Optional.of(brand));
        service.deleteBrand(1);
        verify(brands).delete(brand);
    }
}
