package com.trinhminhvi.techshop.features.product.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.trinhminhvi.techshop.features.cart.entity.CartItem;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.product.service.impl.ProductServiceImpl;
import com.trinhminhvi.techshop.features.order.entity.OrderItem;

@ExtendWith(MockitoExtension.class)
class ProductVariantSoftRemovalTest {
    @Mock private ProductVariantRepository variants;
    @InjectMocks private ProductServiceImpl service;

    @Test
    void removedVariantReferencedByCartAndOrderIsDisabledAndReferencesRemain() {
        var variant = ProductVariant.builder().variantId(8).isActive(true).build();
        var cartItem = CartItem.builder().productVariant(variant).quantity(1).build();
        var orderItem = OrderItem.builder().productVariant(variant).quantity(1).build();
        variant.setCartItems(List.of(cartItem));
        variant.setOrderItems(List.of(orderItem));

        ReflectionTestUtils.invokeMethod(service, "deleteRemovedVariants", List.of(variant), Set.of());

        assertFalse(variant.getIsActive());
        assertSame(variant, cartItem.getProductVariant());
        assertSame(variant, orderItem.getProductVariant());
        verify(variants).save(variant);
        verifyNoMoreInteractions(variants);
    }

    @Test
    void removedUnusedVariantIsAlsoDisabledInsteadOfPhysicallyDeleted() {
        var variant = ProductVariant.builder().variantId(9).isActive(true).build();

        ReflectionTestUtils.invokeMethod(service, "deleteRemovedVariants", List.of(variant), Set.of());

        assertFalse(variant.getIsActive());
        verify(variants).save(variant);
        verifyNoMoreInteractions(variants);
    }

    @Test
    void requestedVariantRemainsActive() {
        var variant = ProductVariant.builder().variantId(10).isActive(true).build();

        ReflectionTestUtils.invokeMethod(service, "deleteRemovedVariants", List.of(variant), Set.of(10));

        assertSame(Boolean.TRUE, variant.getIsActive());
        verifyNoMoreInteractions(variants);
    }
}
