package com.trinhminhvi.techshop.features.coupon.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.coupon.dto.response.CouponDetailResponse;
import com.trinhminhvi.techshop.features.coupon.dto.response.CouponResponse;
import com.trinhminhvi.techshop.features.coupon.dto.response.CouponUsageResponse;
import com.trinhminhvi.techshop.features.coupon.dto.response.CreateCouponResponse;
import com.trinhminhvi.techshop.features.coupon.service.CouponService;

class CouponControllerTest {
    private static final String VALID = """
            {"name":"Sale","code":"SALE10","discount":10,"discountType":"FIXED",
             "minimumOrder":0,"quantity":5,"startDate":"2027-01-01T00:00:00",
             "expireDate":"2027-02-01T00:00:00","active":true}
            """;
    private final ObjectMapper mapper = new ObjectMapper();
    private CouponService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(CouponService.class);
        mvc = MockMvcBuilders.standaloneSetup(new CouponController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of("name", "\"  \""),
                Arguments.of("code", (String) null),
                Arguments.of("discount", "0"),
                Arguments.of("discount", "-1"),
                Arguments.of("discountType", "null"),
                Arguments.of("minimumOrder", "-1"),
                Arguments.of("quantity", "0"),
                Arguments.of("quantity", (String) null),
                Arguments.of("startDate", "null"),
                Arguments.of("expireDate", (String) null));
    }

    private String changeField(String field, String value) throws Exception {
        ObjectNode body = (ObjectNode) mapper.readTree(VALID);
        if (value == null) body.remove(field);
        else body.set(field, mapper.readTree(value));
        return mapper.writeValueAsString(body);
    }

    // POST /admin/coupons
    @Test
    void createAcceptsValidCoupon() throws Exception {
        when(service.createCoupon(any())).thenReturn(CreateCouponResponse.builder().build());
        mvc.perform(post("/admin/coupons").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        verify(service).createCoupon(argThat(r -> "SALE10".equals(r.getCode()) && r.getQuantity() == 5));
    }

    @ParameterizedTest(name = "create invalid {0} = {1}")
    @MethodSource("invalidFields")
    void createRejectsInvalidField(String field, String value) throws Exception {
        mvc.perform(post("/admin/coupons").contentType(MediaType.APPLICATION_JSON).content(changeField(field, value)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }

    @Test
    void createReportsBusinessFailure() throws Exception {
        when(service.createCoupon(any())).thenThrow(new RuntimeException("Coupon code already exists."));
        mvc.perform(post("/admin/coupons").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Coupon code already exists."));
    }

    // PUT /admin/coupons/{id}
    @Test
    void updateAcceptsValidCoupon() throws Exception {
        when(service.updateCoupon(eq(3), any())).thenReturn(CouponDetailResponse.builder().build());
        mvc.perform(put("/admin/coupons/3").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        verify(service).updateCoupon(eq(3), argThat(r -> Boolean.TRUE.equals(r.getActive())));
    }

    @ParameterizedTest(name = "update invalid {0} = {1}")
    @MethodSource("invalidFields")
    void updateRejectsInvalidField(String field, String value) throws Exception {
        mvc.perform(put("/admin/coupons/3").contentType(MediaType.APPLICATION_JSON).content(changeField(field, value)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }

    @Test
    void updateRequiresActive() throws Exception {
        mvc.perform(put("/admin/coupons/3").contentType(MediaType.APPLICATION_JSON).content(changeField("active", null)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void updateReportsMissingCoupon() throws Exception {
        when(service.updateCoupon(eq(99), any())).thenThrow(new RuntimeException("Coupon not found."));
        mvc.perform(put("/admin/coupons/99").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Coupon not found."));
    }

    // GET /admin/coupons/{id}
    @ParameterizedTest
    @ValueSource(ints = {1, 8})
    void detailDelegatesId(int id) throws Exception {
        when(service.getCouponById(id)).thenReturn(CouponDetailResponse.builder().build());
        mvc.perform(get("/admin/coupons/{id}", id)).andExpect(status().isOk());
        verify(service).getCouponById(id);
    }

    @Test
    void detailReportsMissingCoupon() throws Exception {
        when(service.getCouponById(99)).thenThrow(new RuntimeException("Coupon not found."));
        mvc.perform(get("/admin/coupons/99")).andExpect(status().isBadRequest());
    }

    // GET /admin/coupons
    @Test
    void listUsesDefaults() throws Exception {
        when(service.getAllCoupons(any(), any())).thenReturn(
                PageableResponse.<List<CouponResponse>>builder().items(List.of()).build());
        mvc.perform(get("/admin/coupons")).andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isArray());
        verify(service).getAllCoupons(argThat(p -> p.getPageNumber() == 0 && p.getPageSize() == 10), any());
    }

    @Test
    void listPassesFiltersAndSort() throws Exception {
        when(service.getAllCoupons(any(), any())).thenReturn(PageableResponse.<List<CouponResponse>>builder().build());
        mvc.perform(get("/admin/coupons").param("pageNum", "2").param("pageSize", "4")
                .param("sortBy", "name").param("sortDir", "DESC").param("active", "false").param("search", "sale"))
                .andExpect(status().isOk());
        verify(service).getAllCoupons(argThat(p -> p.getPageNumber() == 1 && p.getPageSize() == 4
                && p.getSort().getOrderFor("name").isDescending()),
                argThat(r -> Boolean.FALSE.equals(r.getActive()) && "sale".equals(r.getSearch())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1"})
    void listRejectsInvalidPage(String page) throws Exception {
        mvc.perform(get("/admin/coupons").param("pageNum", page)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    // PATCH /admin/coupons/{id}/status
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void statusAcceptsBoolean(boolean active) throws Exception {
        when(service.updateCouponStatus(eq(3), any())).thenReturn(CouponDetailResponse.builder().build());
        mvc.perform(patch("/admin/coupons/3/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":" + active + "}"))
                .andExpect(status().isOk());
        verify(service).updateCouponStatus(eq(3), argThat(r -> Boolean.valueOf(active).equals(r.getActive())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"active\":null}"})
    void statusRequiresActive(String body) throws Exception {
        mvc.perform(patch("/admin/coupons/3/status").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }

    // GET /admin/coupons/{id}/usages
    @Test
    void usagesUsesDefaultPage() throws Exception {
        when(service.getCouponUsages(eq(3), any(), any())).thenReturn(
                PageableResponse.<List<CouponUsageResponse>>builder().items(List.of()).build());
        mvc.perform(get("/admin/coupons/3/usages")).andExpect(status().isOk());
        verify(service).getCouponUsages(eq(3), argThat(p -> p.getPageNumber() == 0 && p.getPageSize() == 10), any());
    }

    @Test
    void usagesPassesSearchAndPage() throws Exception {
        when(service.getCouponUsages(eq(3), any(), any())).thenReturn(PageableResponse.<List<CouponUsageResponse>>builder().build());
        mvc.perform(get("/admin/coupons/3/usages").param("pageNum", "3").param("pageSize", "2").param("search", "customer"))
                .andExpect(status().isOk());
        verify(service).getCouponUsages(eq(3), argThat(p -> p.getPageNumber() == 2 && p.getPageSize() == 2),
                argThat(r -> "customer".equals(r.getSearch())));
    }

    @Test
    void usagesReportsMissingCoupon() throws Exception {
        when(service.getCouponUsages(eq(99), any(), any())).thenThrow(new RuntimeException("Coupon not found."));
        mvc.perform(get("/admin/coupons/99/usages")).andExpect(status().isBadRequest());
    }
}
