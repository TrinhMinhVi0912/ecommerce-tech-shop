package com.trinhminhvi.techshop.features.dashboard.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.dashboard.dto.response.DashboardSummaryResponse;
import com.trinhminhvi.techshop.features.dashboard.dto.response.OrderStatisticsResponse;
import com.trinhminhvi.techshop.features.dashboard.dto.response.RevenueResponse;
import com.trinhminhvi.techshop.features.dashboard.enums.DashboardPeriod;
import com.trinhminhvi.techshop.features.dashboard.service.DashboardService;

class DashboardControllerTest {
    private DashboardService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(DashboardService.class);
        mvc = MockMvcBuilders.standaloneSetup(new DashboardController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    // GET /admin/dashboard/summary
    @ParameterizedTest
    @ValueSource(longs = {0, 12})
    void summaryReturnsCounts(long count) throws Exception {
        when(service.getSummary()).thenReturn(DashboardSummaryResponse.builder().totalActiveProducts(count).build());
        mvc.perform(get("/admin/dashboard/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalActiveProducts").value(count));
    }

    @Test
    void summaryReportsServiceFailure() throws Exception {
        when(service.getSummary()).thenThrow(new RuntimeException("Unavailable"));
        mvc.perform(get("/admin/dashboard/summary")).andExpect(status().isBadRequest());
    }

    // GET /admin/dashboard/revenue
    @ParameterizedTest
    @ValueSource(strings = {"MONTH", "QUARTER", "YEAR"})
    void revenuePassesPeriod(String type) throws Exception {
        when(service.getRevenue(any())).thenReturn(RevenueResponse.builder().build());
        mvc.perform(get("/admin/dashboard/revenue").param("type", type).param("year", "2026"))
                .andExpect(status().isOk());
        verify(service).getRevenue(argThat(r -> r.getType() == DashboardPeriod.valueOf(type) && r.getYear() == 2026));
    }

    @Test
    void revenueReportsMissingYearFromService() throws Exception {
        when(service.getRevenue(argThat(r -> r.getYear() == null))).thenThrow(new RuntimeException("Year is required."));
        mvc.perform(get("/admin/dashboard/revenue")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Year is required."));
    }

    // GET /admin/dashboard/orders
    @ParameterizedTest
    @ValueSource(strings = {"WEEK", "MONTH", "YEAR"})
    void ordersPassesPeriod(String type) throws Exception {
        when(service.getOrderStatistics(any())).thenReturn(OrderStatisticsResponse.builder().build());
        mvc.perform(get("/admin/dashboard/orders").param("type", type).param("year", "2025"))
                .andExpect(status().isOk());
        verify(service).getOrderStatistics(argThat(r -> r.getType() == DashboardPeriod.valueOf(type) && r.getYear() == 2025));
    }

    @Test
    void ordersReportsServiceFailure() throws Exception {
        when(service.getOrderStatistics(any())).thenThrow(new RuntimeException("Unavailable"));
        mvc.perform(get("/admin/dashboard/orders")).andExpect(status().isBadRequest());
    }

    // GET /admin/dashboard/top-products
    @ParameterizedTest
    @ValueSource(strings = {"MONTH", "QUARTER", "YEAR"})
    void topProductsPassesPeriod(String type) throws Exception {
        when(service.getTopSellingProducts(any())).thenReturn(List.of());
        mvc.perform(get("/admin/dashboard/top-products").param("type", type).param("year", "2025")
                .param("month", "12").param("quarter", "4"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray());
        verify(service).getTopSellingProducts(argThat(r -> r.getType() == DashboardPeriod.valueOf(type)
                && r.getYear() == 2025 && r.getMonth() == 12 && r.getQuarter() == 4));
    }

    @Test
    void topProductsReportsInvalidMonthFromService() throws Exception {
        when(service.getTopSellingProducts(any())).thenThrow(new RuntimeException("Month must be from 1 to 12."));
        mvc.perform(get("/admin/dashboard/top-products").param("type", "MONTH").param("month", "13"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Month must be from 1 to 12."));
    }
}
