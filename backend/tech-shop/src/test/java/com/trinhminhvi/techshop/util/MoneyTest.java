package com.trinhminhvi.techshop.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTest {
    @ParameterizedTest
    @CsvSource({"0.49,0", "0.50,1", "100.49,100", "100.50,101", "12345,12345"})
    void roundsVndHalfUp(String amount, String expected) {
        assertEquals(new BigDecimal(expected), Money.vnd(new BigDecimal(amount)));
    }
}
