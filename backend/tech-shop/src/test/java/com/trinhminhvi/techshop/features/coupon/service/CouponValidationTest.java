package com.trinhminhvi.techshop.features.coupon.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.trinhminhvi.techshop.features.coupon.dto.request.CreateCouponRequest;
import com.trinhminhvi.techshop.features.coupon.dto.request.UpdateCouponRequest;
import com.trinhminhvi.techshop.features.coupon.entity.Coupon;
import com.trinhminhvi.techshop.features.coupon.enums.DiscountType;
import com.trinhminhvi.techshop.features.coupon.mapper.CouponMapper;
import com.trinhminhvi.techshop.features.coupon.repository.CouponRepository;
import com.trinhminhvi.techshop.features.coupon.repository.CouponUsageRepository;
import com.trinhminhvi.techshop.features.coupon.service.impl.CouponServiceImpl;

class CouponValidationTest {
    private CouponRepository repository;
    private CouponServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(CouponRepository.class);
        service = new CouponServiceImpl(repository, mock(CouponUsageRepository.class), mock(CouponMapper.class));
    }

    static Stream<Arguments> invalidRules() {
        return Stream.of(
                Arguments.of("zeroDiscount", "Discount must be greater than zero."),
                Arguments.of("overPercent", "Percentage discount cannot exceed 100%."),
                Arguments.of("missingCap", "Maximum discount is required for percentage coupons."),
                Arguments.of("zeroCap", "Maximum discount is required for percentage coupons."),
                Arguments.of("fixedWithCap", "Maximum discount must be null for fixed discount coupons."),
                Arguments.of("zeroQuantity", "Coupon quantity must be greater than zero."),
                Arguments.of("negativeMinimum", "Minimum order cannot be negative."),
                Arguments.of("sameDates", "Expire date must be after start date."),
                Arguments.of("reverseDates", "Expire date must be after start date."));
    }

    private CreateCouponRequest invalidRequest(String rule) {
        var start = LocalDateTime.of(2027, 1, 1, 0, 0);
        var request = CreateCouponRequest.builder().name("Sale").code("SALE")
                .discount(BigDecimal.TEN).discountType(DiscountType.FIXED).minimumOrder(BigDecimal.ZERO)
                .quantity(1).startDate(start).expireDate(start.plusDays(1)).build();
        switch (rule) {
            case "zeroDiscount" -> request.setDiscount(BigDecimal.ZERO);
            case "overPercent" -> {
                request.setDiscountType(DiscountType.PERCENT);
                request.setDiscount(BigDecimal.valueOf(101));
                request.setMaximumDiscount(BigDecimal.TEN);
            }
            case "missingCap" -> request.setDiscountType(DiscountType.PERCENT);
            case "zeroCap" -> {
                request.setDiscountType(DiscountType.PERCENT);
                request.setMaximumDiscount(BigDecimal.ZERO);
            }
            case "fixedWithCap" -> request.setMaximumDiscount(BigDecimal.ONE);
            case "zeroQuantity" -> request.setQuantity(0);
            case "negativeMinimum" -> request.setMinimumOrder(BigDecimal.valueOf(-1));
            case "sameDates" -> request.setExpireDate(start);
            case "reverseDates" -> request.setExpireDate(start.minusDays(1));
            default -> throw new IllegalArgumentException(rule);
        }
        return request;
    }

    @ParameterizedTest(name = "create rejects {0}")
    @MethodSource("invalidRules")
    void createRejectsInvalidBusinessRule(String rule, String message) {
        var error = assertThrows(RuntimeException.class, () -> service.createCoupon(invalidRequest(rule)));
        assertEquals(message, error.getMessage());
        verify(repository, never()).save(any());
    }

    @ParameterizedTest(name = "update rejects {0}")
    @MethodSource("invalidRules")
    void updateRejectsInvalidBusinessRule(String rule, String message) {
        when(repository.findById(3)).thenReturn(Optional.of(Coupon.builder().couponId(3).build()));
        var create = invalidRequest(rule);
        var request = UpdateCouponRequest.builder().name(create.getName()).code(create.getCode())
                .discount(create.getDiscount()).discountType(create.getDiscountType())
                .maximumDiscount(create.getMaximumDiscount()).minimumOrder(create.getMinimumOrder())
                .quantity(create.getQuantity()).startDate(create.getStartDate()).expireDate(create.getExpireDate())
                .active(true).build();
        var error = assertThrows(RuntimeException.class, () -> service.updateCoupon(3, request));
        assertEquals(message, error.getMessage());
        verify(repository, never()).save(any());
    }
}
