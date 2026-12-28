package com.trinhminhvi.techshop.features.product.search;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Normalizes Vietnamese text for accent-insensitive search matching
 * and safely sanitizes user search queries.
 */
public final class VietnameseTextNormalizer {

    public static final int MAX_QUERY_LENGTH = 100;

    private VietnameseTextNormalizer() {
    }

    public static String sanitizeQuery(String raw) {
        if (raw == null) {
            return "";
        }
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        if (collapsed.length() > MAX_QUERY_LENGTH) {
            return collapsed.substring(0, MAX_QUERY_LENGTH).trim();
        }
        return collapsed;
    }

    public static String normalizeForMatch(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String lower = raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        return Normalizer.normalize(lower, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd');
    }

    public static boolean matchesNormalized(String candidate, String normalizedQuery) {
        if (normalizedQuery.isEmpty() || candidate == null || candidate.isBlank()) {
            return false;
        }
        return normalizeForMatch(candidate).contains(normalizedQuery);
    }
}
