package com.trinhminhvi.techshop.features.dashboard.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.trinhminhvi.techshop.features.dashboard.dto.request.TopProductRequest;
import com.trinhminhvi.techshop.features.dashboard.enums.DashboardPeriod;
import com.trinhminhvi.techshop.features.dashboard.service.impl.DashboardServiceImpl;
import com.trinhminhvi.techshop.features.order.repository.OrderItemRepository;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

class DashboardPeriodTest {
    private OrderItemRepository items;
    private DashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        items = mock(OrderItemRepository.class);
        service = new DashboardServiceImpl(mock(UserRepository.class), mock(ProductRepository.class),
                mock(OrderRepository.class), items);
    }

    static Stream<Arguments> invalidPeriods() {
        return Stream.of(
                Arguments.of(null, 2026, 1, 1, "Dashboard type is required."),
                Arguments.of(DashboardPeriod.MONTH, null, 1, 1, "Year is required."),
                Arguments.of(DashboardPeriod.MONTH, 2026, null, 1, "Month is required."),
                Arguments.of(DashboardPeriod.MONTH, 2026, 0, 1, "Month must be from 1 to 12."),
                Arguments.of(DashboardPeriod.MONTH, 2026, 13, 1, "Month must be from 1 to 12."),
                Arguments.of(DashboardPeriod.QUARTER, 2026, 1, null, "Quarter is required."),
                Arguments.of(DashboardPeriod.QUARTER, 2026, 1, 0, "Quarter must be from 1 to 4."),
                Arguments.of(DashboardPeriod.QUARTER, 2026, 1, 5, "Quarter must be from 1 to 4."),
                Arguments.of(DashboardPeriod.WEEK, 2026, 1, 1, "Unsupported dashboard type"));
    }

    @ParameterizedTest
    @MethodSource("invalidPeriods")
    void rejectsInvalidTopProductPeriod(DashboardPeriod type, Integer year, Integer month, Integer quarter, String message) {
        var request = TopProductRequest.builder().type(type).year(year).month(month).quarter(quarter).build();
        var error = assertThrows(RuntimeException.class, () -> service.getTopSellingProducts(request));
        assertEquals(message, error.getMessage());
        verifyNoInteractions(items);
    }

    @Test
    void leapFebruaryUsesCorrectLastDay() {
        var request = TopProductRequest.builder().type(DashboardPeriod.MONTH).year(2024).month(2).build();
        service.getTopSellingProducts(request);
        verify(items).findTopSellingProducts(LocalDateTime.of(2024, 2, 1, 0, 0),
                LocalDateTime.of(2024, 2, 29, 23, 59, 59));
    }

    @Test
    void lastQuarterUsesOctoberThroughDecember() {
        var request = TopProductRequest.builder().type(DashboardPeriod.QUARTER).year(2026).quarter(4).build();
        service.getTopSellingProducts(request);
        verify(items).findTopSellingProducts(LocalDateTime.of(2026, 10, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59, 59));
    }
}
