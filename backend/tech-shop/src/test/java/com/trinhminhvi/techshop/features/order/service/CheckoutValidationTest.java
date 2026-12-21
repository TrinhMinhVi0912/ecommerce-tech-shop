package com.trinhminhvi.techshop.features.order.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.cart.entity.Cart;
import com.trinhminhvi.techshop.features.cart.entity.CartItem;
import com.trinhminhvi.techshop.features.cart.repository.CartItemRepository;
import com.trinhminhvi.techshop.features.cart.repository.CartRepository;
import com.trinhminhvi.techshop.features.coupon.entity.Coupon;
import com.trinhminhvi.techshop.features.coupon.enums.DiscountType;
import com.trinhminhvi.techshop.features.coupon.repository.CouponRepository;
import com.trinhminhvi.techshop.features.coupon.repository.CouponUsageRepository;
import com.trinhminhvi.techshop.features.order.dto.request.CheckoutRequest;
import com.trinhminhvi.techshop.features.order.dto.request.NewAddressRequest;
import com.trinhminhvi.techshop.features.order.enums.PaymentMethod;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.order.repository.OrderItemRepository;
import com.trinhminhvi.techshop.features.order.service.impl.OrderServiceImpl;
import com.trinhminhvi.techshop.features.payment.repository.PaymentRepository;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CheckoutValidationTest {
    @Mock private UserRepository users;
    @Mock private CartRepository carts;
    @Mock private CartItemRepository cartItems;
    @Mock private CouponRepository coupons;
    @Mock private CouponUsageRepository usages;
    @Mock private OrderRepository orders;
    @Mock private OrderItemRepository orderItems;
    @Mock private PaymentRepository payments;
    @Mock private ProductVariantRepository variants;
    @InjectMocks private OrderServiceImpl service;

    private User user;
    private CheckoutRequest request;

    @BeforeEach
    void setUp() {
        user = User.builder().userId("user-1").fullName("An").phone("0901234567").build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
        request = CheckoutRequest.builder().cartItemIds(List.of(1)).useSavedAddress(false)
                .newAddress(NewAddressRequest.builder().addressLine("12 Main").district("Ba Dinh").city("Hanoi").build())
                .paymentMethod(PaymentMethod.COD).build();
    }

    static Stream<Arguments> invalidAddresses() {
        return Stream.of(
                Arguments.of("savedWithoutId", "Address is required."),
                Arguments.of("missingAddress", "New address is required."),
                Arguments.of("blankLine", "Address line is required."),
                Arguments.of("blankDistrict", "District is required."),
                Arguments.of("blankCity", "City is required."));
    }

    @ParameterizedTest
    @MethodSource("invalidAddresses")
    void rejectsIncompleteAddress(String rule, String message) {
        switch (rule) {
            case "savedWithoutId" -> request.setUseSavedAddress(true);
            case "missingAddress" -> request.setNewAddress(null);
            case "blankLine" -> request.getNewAddress().setAddressLine(" ");
            case "blankDistrict" -> request.getNewAddress().setDistrict("");
            case "blankCity" -> request.getNewAddress().setCity(null);
            default -> throw new IllegalArgumentException(rule);
        }
        var error = assertThrows(RuntimeException.class, () -> service.checkout("user-1", request));
        assertEquals(message, error.getMessage());
        verifyNoInteractions(orders, carts);
    }

    private void prepareCart(int stock, int quantity) {
        var cart = Cart.builder().cartId(3).user(user).build();
        var product = Product.builder().name("Laptop").build();
        var variant = ProductVariant.builder().variantId(3).product(product).sku("SKU-3")
                .variantAttributes(List.of()).stock(stock).price(BigDecimal.valueOf(100)).build();
        var item = CartItem.builder().cartItemId(1).cart(cart).productVariant(variant).quantity(quantity).build();
        when(carts.findCartIdByUser(user)).thenReturn(Optional.of(3));
        when(variants.findAllByIdForUpdate(List.of(3))).thenReturn(List.of(variant));
        when(cartItems.findCheckoutItems(3, List.of(1))).thenReturn(List.of(item));
    }

    static Stream<Arguments> insufficientStock() {
        return Stream.of(Arguments.of(0, 1), Arguments.of(2, 3), Arguments.of(1, 5));
    }

    @ParameterizedTest
    @MethodSource("insufficientStock")
    void rejectsQuantityAboveStock(int stock, int quantity) {
        prepareCart(stock, quantity);
        var error = assertThrows(RuntimeException.class, () -> service.checkout("user-1", request));
        assertEquals("Laptop does not have enough stock.", error.getMessage());
        verifyNoInteractions(orders);
    }

    static Stream<Arguments> invalidCoupons() {
        return Stream.of(
                Arguments.of("missing", "Mã giảm giá không tồn tại"),
                Arguments.of("inactive", "Mã giảm giá không tồn tại"),
                Arguments.of("future", "Mã giảm giá không tồn tại"),
                Arguments.of("expired", "Mã giảm giá đã hết hạn"),
                Arguments.of("exhausted", "Coupon đã hết số lần sử dụng"),
                Arguments.of("minimum", "Đơn hàng nhỏ nhất để áp dụng mã giảm giá là 101"),
                Arguments.of("used", "Bạn đã sử dụng mã giảm giá"));
    }

    @ParameterizedTest
    @MethodSource("invalidCoupons")
    void rejectsInapplicableCoupon(String rule, String message) {
        prepareCart(2, 1);
        request.setCouponCode("SALE");
        var now = LocalDateTime.now();
        var coupon = Coupon.builder().active(true).quantity(1).minimumOrder(BigDecimal.ZERO)
                .startDate(now.minusDays(1)).expireDate(now.plusDays(1)).build();
        switch (rule) {
            case "inactive" -> coupon.setActive(false);
            case "future" -> coupon.setStartDate(now.plusDays(1));
            case "expired" -> coupon.setExpireDate(now.minusDays(1));
            case "exhausted" -> coupon.setQuantity(0);
            case "minimum" -> coupon.setMinimumOrder(BigDecimal.valueOf(101));
            default -> { }
        }
        when(coupons.findByCodeForUpdate("SALE")).thenReturn(rule.equals("missing") ? Optional.empty() : Optional.of(coupon));
        if (rule.equals("used")) when(usages.findUsageForUpdate(user, coupon))
                .thenReturn(Optional.of(com.trinhminhvi.techshop.features.coupon.entity.CouponUsage.builder().build()));
        var error = assertThrows(RuntimeException.class, () -> service.checkout("user-1", request));
        assertEquals(message, error.getMessage());
        verifyNoInteractions(orders);
    }

    private void prepareOrderPersistence() {
        when(orders.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(payments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(cartItems.deleteAllNative(List.of(1))).thenReturn(1);
    }

    @Test
    void checkoutNormalizesCouponCode() {
        prepareCart(2, 1);
        request.setCouponCode("  sAlE  ");
        when(coupons.findByCodeForUpdate("SALE")).thenReturn(Optional.empty());
        var error = assertThrows(RuntimeException.class, () -> service.checkout("user-1", request));
        assertEquals("Mã giảm giá không tồn tại", error.getMessage());
        verify(coupons).findByCodeForUpdate("SALE");
    }

    @Test
    void exactStockCanBePurchased() {
        prepareCart(2, 2);
        prepareOrderPersistence();
        var result = service.checkout("user-1", request);
        assertEquals(0, new BigDecimal("200").compareTo(result.getFinalPrice()));
        verify(variants).saveAll(argThat(list -> list.iterator().next().getStock() == 0));
        verify(orderItems).saveAll(argThat(list -> {
            var item = list.iterator().next();
            return "Laptop".equals(item.getProductNameSnapshot())
                    && "SKU-3".equals(item.getSkuSnapshot())
                    && "[]".equals(item.getAttributesSnapshot());
        }));
    }

    @Test
    void fixedDiscountCannotMakeFinalPriceNegative() {
        prepareCart(2, 1);
        prepareOrderPersistence();
        request.setCouponCode("SALE");
        var coupon = Coupon.builder().active(true).quantity(1).minimumOrder(BigDecimal.ZERO)
                .discountType(DiscountType.FIXED).discount(BigDecimal.valueOf(150)).build();
        when(coupons.findByCodeForUpdate("SALE")).thenReturn(Optional.of(coupon));
        var result = service.checkout("user-1", request);
        assertTrue(result.getFinalPrice().signum() >= 0, "Final price must not be negative");
        assertEquals(0, result.getFinalPrice().signum());
        assertEquals(0, result.getDiscountAmount().compareTo(BigDecimal.valueOf(100)));
        assertEquals(com.trinhminhvi.techshop.features.order.enums.PaymentStatus.SUCCESS, result.getPaymentStatus());
    }
}
