package com.trinhminhvi.techshop.features.dashboard.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.dashboard.dto.request.OrderStatisticsRequest;
import com.trinhminhvi.techshop.features.dashboard.dto.request.RevenueRequest;
import com.trinhminhvi.techshop.features.dashboard.enums.DashboardPeriod;
import com.trinhminhvi.techshop.features.dashboard.service.impl.DashboardServiceImpl;
import com.trinhminhvi.techshop.features.order.enums.OrderStatus;
import com.trinhminhvi.techshop.features.order.repository.OrderItemRepository;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class DashboardAggregationTest {
    @Mock private UserRepository users;
    @Mock private ProductRepository products;
    @Mock private OrderRepository orders;
    @Mock private OrderItemRepository items;
    @InjectMocks private DashboardServiceImpl service;

    @Test
    void summaryUsesCompletedOrders() {
        when(users.countByEnabledTrue()).thenReturn(7L);
        when(products.countByIsActiveTrue()).thenReturn(4L);
        when(orders.countByStatus(OrderStatus.COMPLETED)).thenReturn(2L);
        when(orders.getTotalRevenue(OrderStatus.COMPLETED)).thenReturn(new BigDecimal("125.50"));
        var result = service.getSummary();
        assertEquals(7L, result.getTotalEnableUsers());
        assertEquals(4L, result.getTotalActiveProducts());
        assertEquals(2L, result.getTotalCompleteOrders());
        assertEquals(new BigDecimal("125.50"), result.getTotalRevenue());
    }

    @Test
    void monthlyRevenueFillsMissingMonthsAndSumsAmounts() {
        when(orders.revenueByMonth(2026)).thenReturn(List.of(
                new Object[] {1, new BigDecimal("10.25")}, new Object[] {12, new BigDecimal("20.75")}));
        var result = service.getRevenue(RevenueRequest.builder().type(DashboardPeriod.MONTH).year(2026).build());
        assertEquals(12, result.getItems().size());
        assertEquals(0, result.getItems().get(1).getRevenue().signum());
        assertEquals(0, new BigDecimal("31.00").compareTo(result.getTotalRevenue()));
    }

    @Test
    void quarterlyRevenueFillsMissingQuarters() {
        when(orders.revenueByQuarter(2026)).thenReturn(List.<Object[]>of(new Object[] {4, BigDecimal.TEN}));
        var result = service.getRevenue(RevenueRequest.builder().type(DashboardPeriod.QUARTER).year(2026).build());
        assertEquals(4, result.getItems().size());
        assertEquals(BigDecimal.TEN, result.getTotalRevenue());
        assertEquals(0, result.getItems().get(0).getRevenue().signum());
    }

    @Test
    void emptyYearlyRevenueIsZero() {
        when(orders.revenueByYear()).thenReturn(List.of());
        var result = service.getRevenue(RevenueRequest.builder().type(DashboardPeriod.YEAR).build());
        assertTrue(result.getItems().isEmpty());
        assertEquals(0, result.getTotalRevenue().signum());
    }

    @Test
    void monthlyRevenueRequiresYear() {
        var request = RevenueRequest.builder().type(DashboardPeriod.MONTH).build();
        assertEquals("Year is required.", assertThrows(RuntimeException.class, () -> service.getRevenue(request)).getMessage());
        verifyNoInteractions(orders);
    }

    @Test
    void weeklyOrdersIncludeEveryWeekReturnedByRepository() {
        // MySQL WEEK(created_at, 1) can return week 0 at the start of a year.
        when(orders.orderByWeek(2027)).thenReturn(List.of(new Object[] {0, 2L}, new Object[] {1, 3L}));
        var result = service.getOrderStatistics(new OrderStatisticsRequest(DashboardPeriod.WEEK, 2027));
        assertEquals(5L, result.getTotalOrders());
    }

    @Test
    void monthlyOrdersFillMissingMonths() {
        when(orders.orderByMonth(2026)).thenReturn(List.<Object[]>of(new Object[] {12, 3L}));
        var result = service.getOrderStatistics(new OrderStatisticsRequest(DashboardPeriod.MONTH, 2026));
        assertEquals(12, result.getItems().size());
        assertEquals(3L, result.getTotalOrders());
        assertEquals(0L, result.getItems().get(0).getTotalOrders());
    }
}
