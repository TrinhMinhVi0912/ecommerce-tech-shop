package com.trinhminhvi.techshop.features.product.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.product.dto.request.UpdateProductRequest;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.service.impl.ProductServiceImpl;

@ExtendWith(MockitoExtension.class)
class ProductUpdatePriceTest {
    @Mock private ProductRepository products;
    @InjectMocks private ProductServiceImpl service;

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "-1", "-0.01"})
    void rejectsMissingOrNonPositiveBasePrice(String price) {
        var request = UpdateProductRequest.builder()
                .basePrice(price == null ? null : new BigDecimal(price)).build();
        var error = assertThrows(RuntimeException.class, () -> service.updateProduct(1, request, List.of()));
        assertEquals("Base price must be greater than zero.", error.getMessage());
        verifyNoInteractions(products);
    }
}
