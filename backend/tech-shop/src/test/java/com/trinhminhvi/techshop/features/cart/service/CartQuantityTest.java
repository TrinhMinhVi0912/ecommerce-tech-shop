package com.trinhminhvi.techshop.features.cart.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.cart.dto.request.AddCartItemRequest;
import com.trinhminhvi.techshop.features.cart.dto.request.UpdateCartItemRequest;
import com.trinhminhvi.techshop.features.cart.entity.Cart;
import com.trinhminhvi.techshop.features.cart.entity.CartItem;
import com.trinhminhvi.techshop.features.cart.repository.CartItemRepository;
import com.trinhminhvi.techshop.features.cart.repository.CartRepository;
import com.trinhminhvi.techshop.features.cart.service.impl.CartServiceImpl;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CartQuantityTest {
    @Mock private UserRepository users;
    @Mock private CartRepository carts;
    @Mock private CartItemRepository items;
    @Mock private ProductVariantRepository variants;
    @InjectMocks private CartServiceImpl service;

    private User user;
    private Cart cart;
    private ProductVariant variant;
    private CartItem item;

    @BeforeEach
    void setUp() {
        user = User.builder().userId("user-1").build();
        cart = Cart.builder().cartId(1).user(user).build();
        var product = Product.builder().productId(2).name("Laptop").productImages(List.of()).build();
        variant = ProductVariant.builder().variantId(3).product(product).stock(5)
                .price(BigDecimal.valueOf(100)).variantAttributes(List.of()).build();
        item = CartItem.builder().cartItemId(4).cart(cart).productVariant(variant).quantity(2).build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
    }

    private AddCartItemRequest add(int quantity) {
        return AddCartItemRequest.builder().variantId(3).quantity(quantity).build();
    }

    @ParameterizedTest
    @ValueSource(ints = {-2, 0})
    void addRejectsNonPositiveQuantity(int quantity) {
        when(variants.findById(3)).thenReturn(Optional.of(variant));
        var error = assertThrows(RuntimeException.class, () -> service.addCartItem("user-1", add(quantity)));
        assertEquals("Quantity must be greater than 0", error.getMessage());
        verifyNoInteractions(carts, items);
    }

    @Test
    void addRejectsQuantityAboveStock() {
        when(variants.findById(3)).thenReturn(Optional.of(variant));
        var error = assertThrows(RuntimeException.class, () -> service.addCartItem("user-1", add(6)));
        assertEquals("Insufficient stock", error.getMessage());
        verifyNoInteractions(carts, items);
    }

    @Test
    void addReportsMissingVariant() {
        when(variants.findById(3)).thenReturn(Optional.empty());
        var error = assertThrows(RuntimeException.class, () -> service.addCartItem("user-1", add(1)));
        assertEquals("Product variant not found", error.getMessage());
        verifyNoInteractions(carts, items);
    }

    @Test
    void addingToExistingItemCanReachStockLimit() {
        when(variants.findById(3)).thenReturn(Optional.of(variant));
        when(carts.findByUser(user)).thenReturn(Optional.of(cart));
        when(items.findByCartAndProductVariant(cart, variant)).thenReturn(Optional.of(item));
        service.addCartItem("user-1", add(3));
        assertEquals(5, item.getQuantity());
        verify(items).save(item);
    }

    @Test
    void addingToExistingItemCannotExceedStock() {
        when(variants.findById(3)).thenReturn(Optional.of(variant));
        when(carts.findByUser(user)).thenReturn(Optional.of(cart));
        when(items.findByCartAndProductVariant(cart, variant)).thenReturn(Optional.of(item));
        assertThrows(RuntimeException.class, () -> service.addCartItem("user-1", add(4)));
        assertEquals(2, item.getQuantity());
        verify(items, never()).save(any());
    }

    @Test
    void updateAtStockLimitSucceeds() {
        when(items.findById(4)).thenReturn(Optional.of(item));
        service.updateCartItem("user-1", 4, UpdateCartItemRequest.builder().quantity(5).build());
        assertEquals(5, item.getQuantity());
        verify(items).save(item);
    }

    @Test
    void updateAboveStockLeavesQuantityUnchanged() {
        when(items.findById(4)).thenReturn(Optional.of(item));
        assertThrows(RuntimeException.class,
                () -> service.updateCartItem("user-1", 4, UpdateCartItemRequest.builder().quantity(6).build()));
        assertEquals(2, item.getQuantity());
        verify(items, never()).save(any());
    }

    @Test
    void zeroQuantityRemovesItem() {
        when(items.findById(4)).thenReturn(Optional.of(item));
        service.updateCartItem("user-1", 4, UpdateCartItemRequest.builder().quantity(0).build());
        verify(items).delete(item);
        verify(items, never()).save(any());
    }

    // The service should also preserve non-negative quantities when called directly.
    @Test
    void updateRejectsNegativeQuantity() {
        when(items.findById(4)).thenReturn(Optional.of(item));
        assertThrows(RuntimeException.class,
                () -> service.updateCartItem("user-1", 4, UpdateCartItemRequest.builder().quantity(-1).build()));
        assertEquals(2, item.getQuantity());
        verify(items, never()).save(any());
    }

    @Test
    void updateRejectsMissingQuantity() {
        when(items.findById(4)).thenReturn(Optional.of(item));
        var error = assertThrows(RuntimeException.class,
                () -> service.updateCartItem("user-1", 4, UpdateCartItemRequest.builder().build()));
        assertEquals("Quantity must be zero or greater", error.getMessage());
        assertEquals(2, item.getQuantity());
        verify(items, never()).save(any());
    }

    @Test
    void addRejectsMissingQuantity() {
        when(variants.findById(3)).thenReturn(Optional.of(variant));
        var error = assertThrows(RuntimeException.class,
                () -> service.addCartItem("user-1", AddCartItemRequest.builder().variantId(3).build()));
        assertEquals("Quantity must be greater than 0", error.getMessage());
        verifyNoInteractions(carts, items);
    }

    @Test
    void updateReportsMissingItem() {
        when(items.findById(4)).thenReturn(Optional.empty());
        var error = assertThrows(RuntimeException.class,
                () -> service.updateCartItem("user-1", 4, UpdateCartItemRequest.builder().quantity(1).build()));
        assertEquals("Cart item not found", error.getMessage());
    }

    @Test
    void cartTotalsUseVariantPriceAndQuantity() {
        cart.setCartItems(List.of(item));
        when(carts.findByUser(user)).thenReturn(Optional.of(cart));
        var result = service.getMyCart("user-1");
        assertEquals(2, result.getTotalItems());
        assertEquals(0, BigDecimal.valueOf(200).compareTo(result.getTotalAmount()));
        assertEquals(0, BigDecimal.valueOf(200).compareTo(result.getItems().get(0).getSubTotal()));
    }

    @Test
    void absentCartReturnsEmptySummary() {
        when(carts.findByUser(user)).thenReturn(Optional.empty());
        var result = service.getMyCart("user-1");
        assertEquals(0, result.getTotalItems());
        assertEquals(0, result.getTotalAmount().signum());
        assertTrue(result.getItems().isEmpty());
    }
}
