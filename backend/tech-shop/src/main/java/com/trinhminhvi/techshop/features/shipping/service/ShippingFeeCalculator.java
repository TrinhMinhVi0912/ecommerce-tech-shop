package com.trinhminhvi.techshop.features.shipping.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.features.shipping.enums.ShippingRegion;
import com.trinhminhvi.techshop.util.Money;

/**
 * Regional shipping fee calculator (inner-city vs. province with free-shipping threshold).
 */
@Component
public class ShippingFeeCalculator {

    public static final BigDecimal FREE_SHIPPING_THRESHOLD = BigDecimal.valueOf(2_000_000L);
    public static final BigDecimal INNER_CITY_FEE = BigDecimal.valueOf(30_000L);
    public static final BigDecimal PROVINCE_FEE = BigDecimal.valueOf(45_000L);

    private static final Set<String> INNER_CITY_KEYS = Set.of(
            "ho chi minh",
            "tp ho chi minh",
            "tp. ho chi minh",
            "tp.hcm",
            "tphcm",
            "hcm",
            "sai gon",
            "ha noi",
            "tp ha noi",
            "tp. ha noi",
            "hanoi"
    );

    public record QuoteResult(BigDecimal fee, ShippingRegion region, boolean freeShippingApplied) {
    }

    public QuoteResult calculate(String city, BigDecimal subtotal) {
        if (city == null || city.isBlank()) {
            throw new BadRequestException(ErrorCode.SHIPPING_FEE_INPUT_INVALID, "City is required for shipping quote.");
        }
        if (subtotal == null || subtotal.signum() < 0) {
            throw new BadRequestException(ErrorCode.SHIPPING_FEE_INPUT_INVALID, "Order subtotal cannot be negative.");
        }

        BigDecimal normalizedSubtotal = Money.vnd(subtotal);
        if (normalizedSubtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0) {
            return new QuoteResult(BigDecimal.ZERO, ShippingRegion.FREE_THRESHOLD, true);
        }

        String cityKey = normalizeCity(city);
        if (INNER_CITY_KEYS.contains(cityKey)) {
            return new QuoteResult(Money.vnd(INNER_CITY_FEE), ShippingRegion.INNER_CITY, false);
        }
        return new QuoteResult(Money.vnd(PROVINCE_FEE), ShippingRegion.PROVINCE, false);
    }

    private String normalizeCity(String raw) {
        String collapsed = raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        String stripped = Normalizer.normalize(collapsed, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd');
        return stripped;
    }
}
