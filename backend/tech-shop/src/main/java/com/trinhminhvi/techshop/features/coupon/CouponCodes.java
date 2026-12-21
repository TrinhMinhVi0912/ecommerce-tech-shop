package com.trinhminhvi.techshop.features.coupon;

import java.util.Locale;

public final class CouponCodes {
    private CouponCodes() {
    }

    public static String normalize(String code) {
        return code == null ? null : code.trim().toUpperCase(Locale.ROOT);
    }
}
