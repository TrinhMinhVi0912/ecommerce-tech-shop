package com.trinhminhvi.techshop.features.coupon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class CouponCodesTest {
    static Stream<Arguments> normalizationCases() {
        return Stream.of(
                Arguments.of("sale2026", "SALE2026"),
                Arguments.of("  sAlE2026  ", "SALE2026"),
                Arguments.of("", ""),
                Arguments.of("   ", ""),
                Arguments.of("i-deal", "I-DEAL"));
    }

    @ParameterizedTest
    @MethodSource("normalizationCases")
    void trimsAndUppercasesIndependentOfDefaultLocale(String code, String expected) {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals(expected, CouponCodes.normalize(code));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @org.junit.jupiter.api.Test
    void preservesNullForOptionalCouponCode() {
        assertNull(CouponCodes.normalize(null));
    }
}
