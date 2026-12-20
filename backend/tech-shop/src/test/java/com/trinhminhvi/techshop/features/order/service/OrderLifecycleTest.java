package com.trinhminhvi.techshop.features.order.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.coupon.entity.Coupon;
import com.trinhminhvi.techshop.features.coupon.repository.CouponRepository;
import com.trinhminhvi.techshop.features.coupon.repository.CouponUsageRepository;
import com.trinhminhvi.techshop.features.order.dto.request.UpdateOrderStatusRequest;
import com.trinhminhvi.techshop.features.order.entity.Order;
import com.trinhminhvi.techshop.features.order.entity.OrderItem;
import com.trinhminhvi.techshop.features.order.enums.OrderStatus;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.order.service.impl.OrderServiceImpl;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class OrderLifecycleTest {
    @Mock private UserRepository users;
    @Mock private OrderRepository orders;
    @Mock private ProductVariantRepository variants;
    @Mock private CouponRepository coupons;
    @Mock private CouponUsageRepository usages;
    @InjectMocks private OrderServiceImpl service;

    @Test
    void cancellingPendingOrderRestoresStockAndCoupon() {
        var user = User.builder().userId("user-1").build();
        var variant = ProductVariant.builder().stock(4).build();
        var coupon = Coupon.builder().quantity(2).build();
        var order = Order.builder().orderId("order-1").user(user).status(OrderStatus.PENDING)
                .coupon(coupon).orderItems(List.of(OrderItem.builder().productVariant(variant).quantity(3).build())).build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
        when(orders.findByOrderIdAndUser("order-1", user)).thenReturn(Optional.of(order));

        service.cancelOrder("user-1", "order-1");

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(7, variant.getStock());
        assertEquals(3, coupon.getQuantity());
        verify(orders).save(order);
        verify(variants).saveAll(List.of(variant));
        verify(usages).deleteByUserAndCoupon(user, coupon);
        verify(coupons).save(coupon);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"PROCESSING", "SHIPPING", "DELIVERED", "COMPLETED", "CANCELLED"})
    void customerCannotCancelNonPendingOrder(OrderStatus status) {
        var user = User.builder().userId("user-1").build();
        var order = Order.builder().status(status).build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
        when(orders.findByOrderIdAndUser("order-1", user)).thenReturn(Optional.of(order));
        var error = assertThrows(RuntimeException.class, () -> service.cancelOrder("user-1", "order-1"));
        assertEquals("Only pending orders can be cancelled.", error.getMessage());
        assertEquals(status, order.getStatus());
        verify(orders, never()).save(any());
        verifyNoInteractions(variants, coupons, usages);
    }

    @Test
    void adminCancellationRestoresStock() {
        var variant = ProductVariant.builder().stock(1).build();
        var order = Order.builder().status(OrderStatus.SHIPPING)
                .orderItems(List.of(OrderItem.builder().productVariant(variant).quantity(2).build())).build();
        when(orders.findById("order-1")).thenReturn(Optional.of(order));
        service.updateOrderStatusForAdmin("order-1", UpdateOrderStatusRequest.builder().status(OrderStatus.CANCELLED).build());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(3, variant.getStock());
        verify(variants).saveAll(List.of(variant));
    }

    @Test
    void repeatingSameStatusDoesNotRestoreStockAgain() {
        var order = Order.builder().status(OrderStatus.CANCELLED).build();
        when(orders.findById("order-1")).thenReturn(Optional.of(order));
        service.updateOrderStatusForAdmin("order-1", UpdateOrderStatusRequest.builder().status(OrderStatus.CANCELLED).build());
        verify(orders, never()).save(any());
        verifyNoInteractions(variants, coupons, usages);
    }

    static Stream<Arguments> invalidTransitions() {
        return Stream.of(
                Arguments.of(OrderStatus.CANCELLED, OrderStatus.PENDING),
                Arguments.of(OrderStatus.CANCELLED, OrderStatus.SHIPPING),
                Arguments.of(OrderStatus.COMPLETED, OrderStatus.PENDING),
                Arguments.of(OrderStatus.SHIPPING, OrderStatus.PENDING),
                Arguments.of(OrderStatus.PENDING, OrderStatus.COMPLETED));
    }

    // Proposed lifecycle: terminal states cannot be reopened and steps cannot be skipped or reversed.
    @ParameterizedTest
    @MethodSource("invalidTransitions")
    void adminRejectsInvalidTransition(OrderStatus current, OrderStatus next) {
        var order = Order.builder().status(current).build();
        when(orders.findById("order-1")).thenReturn(Optional.of(order));
        var request = UpdateOrderStatusRequest.builder().status(next).build();
        assertThrows(RuntimeException.class, () -> service.updateOrderStatusForAdmin("order-1", request));
        assertEquals(current, order.getStatus());
        verify(orders, never()).save(any());
    }
}
