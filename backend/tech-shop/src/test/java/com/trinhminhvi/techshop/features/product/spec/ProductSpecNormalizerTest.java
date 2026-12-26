package com.trinhminhvi.techshop.features.product.spec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ErrorCode;

class ProductSpecNormalizerTest {

    @Test
    void normalizesCoreKeysAndVietnameseAliases() {
        assertEquals("CPU", ProductSpecNormalizer.normalizeKey("vi xử lý"));
        assertEquals("CPU", ProductSpecNormalizer.normalizeKey("  Processor "));
        assertEquals("RAM", ProductSpecNormalizer.normalizeKey("bộ nhớ"));
        assertEquals("GPU", ProductSpecNormalizer.normalizeKey("VGA"));
        assertEquals("SCREEN", ProductSpecNormalizer.normalizeKey("màn hình"));
        assertEquals("STORAGE", ProductSpecNormalizer.normalizeKey("Ổ cứng"));
        assertEquals("REFRESH_RATE", ProductSpecNormalizer.normalizeKey("refresh rate"));
    }

    @Test
    void normalizesRamAndStorageCapacityUnitsToGb() {
        var ram = ProductSpecNormalizer.normalize("ram", "16gb");
        assertEquals("RAM", ram.specKey());
        assertEquals("16 GB", ram.normalizedValue());
        assertEquals(new BigDecimal("16.00"), ram.numericValue());
        assertEquals("GB", ram.unit());

        var storageTb = ProductSpecNormalizer.normalize("storage", "1 TB");
        assertEquals("1024 GB", storageTb.normalizedValue());
        assertEquals(new BigDecimal("1024.00"), storageTb.numericValue());
        assertEquals("GB", storageTb.unit());

        var storageSsd = ProductSpecNormalizer.normalize("ổ cứng", "512gb ssd");
        assertEquals("STORAGE", storageSsd.specKey());
        assertEquals("512 GB SSD", storageSsd.normalizedValue());
        assertEquals(new BigDecimal("512.00"), storageSsd.numericValue());
        assertEquals("GB", storageSsd.unit());
    }

    @Test
    void normalizesScreenSizeWithQuotesOrCommaDecimal() {
        var screen1 = ProductSpecNormalizer.normalize("screen", "15.6\"");
        assertEquals("SCREEN", screen1.specKey());
        assertEquals("15.6 INCH", screen1.normalizedValue());
        assertEquals(new BigDecimal("15.60"), screen1.numericValue());
        assertEquals("INCH", screen1.unit());

        var screen2 = ProductSpecNormalizer.normalize("màn hình", "14,5 inch OLED");
        assertEquals("14.5 INCH OLED", screen2.normalizedValue());
        assertEquals(new BigDecimal("14.50"), screen2.numericValue());
    }

    @Test
    void normalizesTextSpecsWithoutNumericUnits() {
        var cpu = ProductSpecNormalizer.normalize("cpu", "  Intel   Core   i7-13700H ");
        assertEquals("CPU", cpu.specKey());
        assertEquals("Intel Core i7-13700H", cpu.specValue());
        assertEquals("INTEL CORE I7-13700H", cpu.normalizedValue());
        assertNull(cpu.numericValue());
        assertNull(cpu.unit());
    }

    @Test
    void rejectsInvalidUnitsWhenStrict() {
        BadRequestException ramEx = assertThrows(
                BadRequestException.class,
                () -> ProductSpecNormalizer.normalize("RAM", "16 KG", true)
        );
        assertEquals(ErrorCode.INVALID_SPEC_UNIT, ramEx.getErrorCode());

        BadRequestException screenEx = assertThrows(
                BadRequestException.class,
                () -> ProductSpecNormalizer.normalize("SCREEN", "FHD IPS", true)
        );
        assertEquals(ErrorCode.INVALID_SPEC_UNIT, screenEx.getErrorCode());
    }

    @Test
    void preservesTextWhenNonStrictFilterParsing() {
        var parsed = ProductSpecNormalizer.normalize("RAM", "LPDDR5", false);
        assertEquals("LPDDR5", parsed.normalizedValue());
        assertNull(parsed.numericValue());
        assertNull(parsed.unit());
    }

    @Test
    void rejectsBlankKeyOrValue() {
        BadRequestException keyEx = assertThrows(
                BadRequestException.class,
                () -> ProductSpecNormalizer.normalize("  ", "16GB")
        );
        assertEquals(ErrorCode.INVALID_SPEC_KEY, keyEx.getErrorCode());

        BadRequestException valEx = assertThrows(
                BadRequestException.class,
                () -> ProductSpecNormalizer.normalize("RAM", "   ")
        );
        assertEquals(ErrorCode.INVALID_SPEC_VALUE, valEx.getErrorCode());
    }
}
