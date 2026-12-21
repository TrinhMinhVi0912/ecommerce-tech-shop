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
import com.trinhminhvi.techshop.features.order.enums.PaymentMethod;
import com.trinhminhvi.techshop.features.order.enums.PaymentStatus;
import com.trinhminhvi.techshop.features.payment.entity.Payment;
import com.trinhminhvi.techshop.features.payment.repository.PaymentRepository;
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
    @Mock private PaymentRepository payments;
    @InjectMocks private OrderServiceImpl service;

    @Test
    void cancellingPendingOrderRestoresStockAndCoupon() {
        var user = User.builder().userId("user-1").build();
        var variant = ProductVariant.builder().variantId(3).stock(4).build();
        var coupon = Coupon.builder().couponId(5).quantity(2).build();
        var order = Order.builder().orderId("order-1").user(user).status(OrderStatus.PENDING)
                .coupon(coupon).orderItems(List.of(OrderItem.builder().productVariant(variant).quantity(3).build())).build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
        when(orders.findByIdAndUserForUpdate("order-1", user)).thenReturn(Optional.of(order));
        when(variants.findAllByIdForUpdate(List.of(3))).thenReturn(List.of(variant));
        when(coupons.findByIdForUpdate(5)).thenReturn(Optional.of(coupon));
        when(usages.deleteByOrder(order)).thenReturn(1);

        service.cancelOrder("user-1", "order-1");

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(7, variant.getStock());
        assertEquals(3, coupon.getQuantity());
        verify(orders).save(order);
        verify(variants).saveAll(List.of(variant));
        verify(usages).deleteByOrder(order);
        verify(coupons).save(coupon);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"SHIPPING", "DELIVERED", "COMPLETED", "CANCELLED"})
    void customerCannotCancelAfterShipping(OrderStatus status) {
        var user = User.builder().userId("user-1").build();
        var order = Order.builder().status(status).build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
        when(orders.findByIdAndUserForUpdate("order-1", user)).thenReturn(Optional.of(order));
        var error = assertThrows(RuntimeException.class, () -> service.cancelOrder("user-1", "order-1"));
        assertEquals("Only orders before shipping can be cancelled.", error.getMessage());
        assertEquals(status, order.getStatus());
        verify(orders, never()).save(any());
        verifyNoInteractions(variants, coupons, usages);
    }

    @Test
    void adminCancellationRestoresStock() {
        var variant = ProductVariant.builder().variantId(3).stock(1).build();
        var order = Order.builder().status(OrderStatus.PROCESSING)
                .orderItems(List.of(OrderItem.builder().productVariant(variant).quantity(2).build())).build();
        when(orders.findByIdForUpdate("order-1")).thenReturn(Optional.of(order));
        when(variants.findAllByIdForUpdate(List.of(3))).thenReturn(List.of(variant));
        service.updateOrderStatusForAdmin("order-1", UpdateOrderStatusRequest.builder().status(OrderStatus.CANCELLED).build());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(3, variant.getStock());
        verify(variants).saveAll(List.of(variant));
    }

    @Test
    void repeatingSameStatusDoesNotRestoreStockAgain() {
        var order = Order.builder().status(OrderStatus.CANCELLED).build();
        when(orders.findByIdForUpdate("order-1")).thenReturn(Optional.of(order));
        service.updateOrderStatusForAdmin("order-1", UpdateOrderStatusRequest.builder().status(OrderStatus.CANCELLED).build());
        verify(orders, never()).save(any());
        verifyNoInteractions(variants, coupons, usages);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"PENDING", "CONFIRMED", "PROCESSING"})
    void customerCanCancelBeforeShipping(OrderStatus status) {
        var user = User.builder().userId("user-1").build();
        var order = Order.builder().status(status).orderItems(List.of()).build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
        when(orders.findByIdAndUserForUpdate("order-1", user)).thenReturn(Optional.of(order));
        service.cancelOrder("user-1", "order-1");
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertNotNull(order.getUpdatedAt());
    }

    @ParameterizedTest
    @EnumSource(value = PaymentStatus.class, names = {"PENDING", "FAILED", "CANCELLED", "EXPIRED", "SUCCESS"})
    void onlineCancellationLeavesUnpaidForManualHandling(PaymentStatus previous) {
        var payment = Payment.builder().method(PaymentMethod.VNPAY).status(previous)
                .amount(java.math.BigDecimal.TEN).build();
        var order = Order.builder().status(OrderStatus.PENDING).payment(payment).orderItems(List.of()).build();
        when(orders.findByIdForUpdate("order-1")).thenReturn(Optional.of(order));
        service.updateOrderStatusForAdmin("order-1", UpdateOrderStatusRequest.builder().status(OrderStatus.CANCELLED).build());
        assertEquals(previous == PaymentStatus.SUCCESS ? PaymentStatus.REFUND_PENDING : PaymentStatus.PENDING,
                payment.getStatus());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(payments).save(payment);
    }

    static Stream<Arguments> validTransitions() {
        return Stream.of(
                Arguments.of(OrderStatus.PENDING, OrderStatus.CONFIRMED),
                Arguments.of(OrderStatus.CONFIRMED, OrderStatus.PROCESSING),
                Arguments.of(OrderStatus.PROCESSING, OrderStatus.SHIPPING),
                Arguments.of(OrderStatus.SHIPPING, OrderStatus.DELIVERED),
                Arguments.of(OrderStatus.DELIVERED, OrderStatus.COMPLETED));
    }

    @ParameterizedTest
    @MethodSource("validTransitions")
    void adminCanAdvanceOneStep(OrderStatus current, OrderStatus next) {
        var order = Order.builder().status(current).build();
        when(orders.findByIdForUpdate("order-1")).thenReturn(Optional.of(order));
        service.updateOrderStatusForAdmin("order-1", UpdateOrderStatusRequest.builder().status(next).build());
        assertEquals(next, order.getStatus());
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
        when(orders.findByIdForUpdate("order-1")).thenReturn(Optional.of(order));
        var request = UpdateOrderStatusRequest.builder().status(next).build();
        assertThrows(RuntimeException.class, () -> service.updateOrderStatusForAdmin("order-1", request));
        assertEquals(current, order.getStatus());
        verify(orders, never()).save(any());
    }
}
