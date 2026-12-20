package com.trinhminhvi.techshop.features.cart.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.trinhminhvi.techshop.features.cart.dto.request.AddCartItemRequest;
import com.trinhminhvi.techshop.features.cart.dto.request.UpdateCartItemRequest;
import com.trinhminhvi.techshop.features.cart.dto.response.CartResponse;
import com.trinhminhvi.techshop.features.cart.service.CartService;
import com.trinhminhvi.techshop.security.CustomUserDetails;
import com.trinhminhvi.techshop.security.JwtService;

class CartControllerTest {
    private final CartService service = mock(CartService.class);
    private final CustomUserDetails user = mock(CustomUserDetails.class);
    private CartController controller;

    @BeforeEach
    void setUp() {
        when(user.getUserId()).thenReturn("user-1");
        controller = new CartController(mock(JwtService.class), service);
    }

    // GET /cart
    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void getCartReturnsServiceResult(int count) {
        CartResponse cart = CartResponse.builder().cartId(2).totalItems(count)
                .totalAmount(BigDecimal.valueOf(count * 100)).items(List.of()).build();
        when(service.getMyCart("user-1")).thenReturn(cart);
        var result = controller.getMyCart(user);
        assertTrue(result.isSuccess());
        assertSame(cart, result.getData());
        verify(service).getMyCart("user-1");
    }

    @Test
    void getCartPropagatesServiceFailure() {
        when(service.getMyCart("user-1")).thenThrow(new RuntimeException("Cart unavailable"));
        assertThrows(RuntimeException.class, () -> controller.getMyCart(user));
    }

    // POST /cart/items
    @ParameterizedTest
    @ValueSource(ints = {1, 4})
    void addDelegatesQuantity(int quantity) {
        var request = AddCartItemRequest.builder().variantId(5).quantity(quantity).build();
        assertTrue(controller.addCartItem(request, user).isSuccess());
        verify(service).addCartItem("user-1", request);
    }

    @Test
    void addPropagatesServiceFailure() {
        var request = AddCartItemRequest.builder().variantId(5).quantity(1).build();
        doThrow(new RuntimeException("Insufficient stock")).when(service).addCartItem("user-1", request);
        assertThrows(RuntimeException.class, () -> controller.addCartItem(request, user));
    }

    // PUT /cart/items/{cartItemId}
    @ParameterizedTest
    @ValueSource(ints = {0, 3})
    void updateDelegatesQuantity(int quantity) {
        var request = UpdateCartItemRequest.builder().quantity(quantity).build();
        assertTrue(controller.updateCartItem(8, request, user).isSuccess());
        verify(service).updateCartItem("user-1", 8, request);
    }

    @Test
    void updatePropagatesServiceFailure() {
        var request = UpdateCartItemRequest.builder().quantity(1).build();
        doThrow(new RuntimeException("Item not found")).when(service).updateCartItem("user-1", 8, request);
        assertThrows(RuntimeException.class, () -> controller.updateCartItem(8, request, user));
    }

    // DELETE /cart/items/{cartItemId}
    @ParameterizedTest
    @ValueSource(ints = {2, 8})
    void deleteDelegatesItemId(int id) {
        assertTrue(controller.deleteCartItem(id, user).isSuccess());
        verify(service).deleteCartItem("user-1", id);
    }

    @Test
    void deletePropagatesServiceFailure() {
        doThrow(new RuntimeException("Item not found")).when(service).deleteCartItem("user-1", 99);
        assertThrows(RuntimeException.class, () -> controller.deleteCartItem(99, user));
    }
}
