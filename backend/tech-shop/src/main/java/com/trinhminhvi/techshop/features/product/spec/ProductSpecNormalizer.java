package com.trinhminhvi.techshop.features.product.spec;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ErrorCode;

/**
 * Normalizes technical specification keys, values, numeric measurements, and units
 * for consistent storage, filtering, and product comparison.
 */
public final class ProductSpecNormalizer {

    public static final String KEY_CPU = "CPU";
    public static final String KEY_RAM = "RAM";
    public static final String KEY_GPU = "GPU";
    public static final String KEY_SCREEN = "SCREEN";
    public static final String KEY_STORAGE = "STORAGE";

    private static final BigDecimal GB_PER_TB = BigDecimal.valueOf(1024);

    private static final Pattern CAPACITY_PATTERN =
            Pattern.compile("^(\\d+(?:[.,]\\d+)?)\\s*(TB|GB|G|T)(?:\\s+(.*))?$", Pattern.CASE_INSENSITIVE);

    private static final Pattern SCREEN_PATTERN =
            Pattern.compile("^(\\d+(?:[.,]\\d+)?)\\s*(?:INCH|IN|\"|'')?(?:\\s+(.*))?$", Pattern.CASE_INSENSITIVE);

    private static final Map<String, List<String>> KEY_ALIASES = Map.of(
            KEY_CPU, List.of("cpu", "vi xử lý", "vi xu ly", "processor"),
            KEY_RAM, List.of("ram", "bộ nhớ", "bo nho", "memory"),
            KEY_GPU, List.of("gpu", "card đồ họa", "card do hoa", "vga", "graphics"),
            KEY_SCREEN, List.of("screen", "màn hình", "man hinh", "display", "kích thước màn hình"),
            KEY_STORAGE, List.of("storage", "ổ cứng", "o cung", "ssd", "hdd", "rom")
    );

    private static final Set<String> CAPACITY_KEYS = Set.of(KEY_RAM, KEY_STORAGE);

    private ProductSpecNormalizer() {
    }

    public record NormalizedSpec(
            String specKey,
            String specValue,
            String normalizedValue,
            BigDecimal numericValue,
            String unit
    ) {
    }

    public static String normalizeKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new BadRequestException(ErrorCode.INVALID_SPEC_KEY, "Spec key cannot be blank.");
        }
        String cleaned = collapseWhitespace(rawKey).toLowerCase(Locale.ROOT);
        for (Map.Entry<String, List<String>> entry : KEY_ALIASES.entrySet()) {
            if (entry.getValue().contains(cleaned)) {
                return entry.getKey();
            }
        }
        String fallback = cleaned.toUpperCase(Locale.ROOT).replace(' ', '_');
        if (fallback.length() > 50) {
            throw new BadRequestException(ErrorCode.INVALID_SPEC_KEY, "Spec key is too long: " + rawKey);
        }
        return fallback;
    }

    public static List<String> getAliasesForKey(String normalizedKey) {
        return KEY_ALIASES.getOrDefault(normalizedKey, List.of(normalizedKey.toLowerCase(Locale.ROOT)));
    }

    public static NormalizedSpec normalize(String rawKey, String rawValue) {
        return normalize(rawKey, rawValue, true);
    }

    public static NormalizedSpec normalize(String rawKey, String rawValue, boolean strictUnits) {
        String key = normalizeKey(rawKey);
        if (rawValue == null || rawValue.isBlank()) {
            throw new BadRequestException(ErrorCode.INVALID_SPEC_VALUE, "Spec value cannot be blank for key: " + key);
        }

        String displayValue = collapseWhitespace(rawValue);

        if (CAPACITY_KEYS.contains(key)) {
            return normalizeCapacity(key, displayValue, strictUnits);
        }
        if (KEY_SCREEN.equals(key)) {
            return normalizeScreen(key, displayValue, strictUnits);
        }

        return new NormalizedSpec(
                key,
                displayValue,
                displayValue.toUpperCase(Locale.ROOT),
                null,
                null
        );
    }

    private static NormalizedSpec normalizeCapacity(String key, String displayValue, boolean strictUnits) {
        Matcher matcher = CAPACITY_PATTERN.matcher(displayValue);
        if (!matcher.matches()) {
            if (strictUnits) {
                throw new BadRequestException(
                        ErrorCode.INVALID_SPEC_UNIT,
                        "Invalid unit for " + key + ": '" + displayValue + "'. Expected GB or TB."
                );
            }
            return new NormalizedSpec(key, displayValue, displayValue.toUpperCase(Locale.ROOT), null, null);
        }

        BigDecimal rawNumber = parseDecimal(matcher.group(1));
        String unitToken = matcher.group(2).toUpperCase(Locale.ROOT);
        String suffix = matcher.group(3) != null ? collapseWhitespace(matcher.group(3)).toUpperCase(Locale.ROOT) : "";

        BigDecimal gbValue = (unitToken.startsWith("T") ? rawNumber.multiply(GB_PER_TB) : rawNumber)
                .stripTrailingZeros();
        if (gbValue.scale() < 0) {
            gbValue = gbValue.setScale(0, RoundingMode.UNNECESSARY);
        }

        String numberText = gbValue.toPlainString();
        String normalizedValue = suffix.isEmpty() ? numberText + " GB" : numberText + " GB " + suffix;
        return new NormalizedSpec(key, displayValue, normalizedValue, gbValue.setScale(2, RoundingMode.HALF_UP), "GB");
    }

    private static NormalizedSpec normalizeScreen(String key, String displayValue, boolean strictUnits) {
        Matcher matcher = SCREEN_PATTERN.matcher(displayValue);
        if (!matcher.matches()) {
            if (strictUnits) {
                throw new BadRequestException(
                        ErrorCode.INVALID_SPEC_UNIT,
                        "Invalid screen size for " + key + ": '" + displayValue + "'. Expected inch value."
                );
            }
            return new NormalizedSpec(key, displayValue, displayValue.toUpperCase(Locale.ROOT), null, null);
        }

        BigDecimal inches = parseDecimal(matcher.group(1)).stripTrailingZeros();
        if (inches.scale() < 0) {
            inches = inches.setScale(0, RoundingMode.UNNECESSARY);
        }
        String suffix = matcher.group(2) != null ? collapseWhitespace(matcher.group(2)).toUpperCase(Locale.ROOT) : "";
        String normalizedValue = suffix.isEmpty()
                ? inches.toPlainString() + " INCH"
                : inches.toPlainString() + " INCH " + suffix;
        return new NormalizedSpec(key, displayValue, normalizedValue, inches.setScale(2, RoundingMode.HALF_UP), "INCH");
    }

    private static BigDecimal parseDecimal(String text) {
        return new BigDecimal(text.replace(',', '.'));
    }

    private static String collapseWhitespace(String value) {
        return value.trim().replaceAll("\\s+", " ");
    }
}
