package com.trinhminhvi.techshop.features.order.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.order.dto.request.CheckoutRequest;
import com.trinhminhvi.techshop.features.order.dto.request.GetMyOrdersRequest;
import com.trinhminhvi.techshop.features.order.dto.response.CheckoutResponse;
import com.trinhminhvi.techshop.features.order.dto.response.OrderDetailResponse;
import com.trinhminhvi.techshop.features.order.dto.response.OrderSummaryForAdminResponse;
import com.trinhminhvi.techshop.features.order.dto.response.OrderSummaryResponse;
import com.trinhminhvi.techshop.features.order.enums.PaymentMethod;
import com.trinhminhvi.techshop.features.order.service.OrderService;
import com.trinhminhvi.techshop.security.CustomUserDetails;
import com.trinhminhvi.techshop.security.JwtService;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class OrderControllerTest {
    private static ValidatorFactory validationFactory;
    private static Validator validator;
    private OrderService service;
    private CustomUserDetails user;
    private OrderController controller;
    private MockMvc admin;

    @BeforeAll
    static void initValidation() {
        validationFactory = Validation.buildDefaultValidatorFactory();
        validator = validationFactory.getValidator();
    }

    @AfterAll
    static void closeValidation() {
        validationFactory.close();
    }

    @BeforeEach
    void setUp() {
        service = mock(OrderService.class);
        user = mock(CustomUserDetails.class);
        when(user.getUserId()).thenReturn("user-1");
        controller = new OrderController(service, mock(JwtService.class));
        admin = MockMvcBuilders.standaloneSetup(new OrderAdminController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    // GET /orders
    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void listPassesPage(int page) {
        var request = GetMyOrdersRequest.builder().pageNum(page).build();
        var data = PageableResponse.<List<OrderSummaryResponse>>builder().pageNum(page).items(List.of()).build();
        when(service.getMyOrders("user-1", request)).thenReturn(data);
        assertSame(data, controller.getMyOrders(request, user).getData());
        verify(service).getMyOrders("user-1", request);
    }

    @Test
    void listPropagatesFailure() {
        var request = new GetMyOrdersRequest();
        when(service.getMyOrders("user-1", request)).thenThrow(new RuntimeException("Unavailable"));
        assertThrows(RuntimeException.class, () -> controller.getMyOrders(request, user));
    }

    // GET /orders/{orderId}
    @ParameterizedTest
    @ValueSource(strings = {"order-1", "order-2"})
    void detailReturnsRequestedOrder(String id) {
        var data = OrderDetailResponse.builder().orderId(id).build();
        when(service.getMyOrderDetail("user-1", id)).thenReturn(data);
        assertSame(data, controller.getMyOrderDetail(id, user).getData());
    }

    @Test
    void detailPropagatesMissingOrder() {
        when(service.getMyOrderDetail("user-1", "missing")).thenThrow(new RuntimeException("Order not found"));
        assertThrows(RuntimeException.class, () -> controller.getMyOrderDetail("missing", user));
    }

    // POST /orders/checkout
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void checkoutPassesAddressChoice(boolean saved) {
        var request = CheckoutRequest.builder().cartItemIds(List.of(1)).useSavedAddress(saved)
                .addressId(saved ? 2 : null).paymentMethod(PaymentMethod.COD).build();
        var data = CheckoutResponse.builder().orderId("order-1").finalPrice(BigDecimal.TEN).build();
        when(service.checkout("user-1", request)).thenReturn(data);
        assertSame(data, controller.checkout(request, user).getData());
    }

    @Test
    void checkoutPropagatesStockFailure() {
        var request = CheckoutRequest.builder().cartItemIds(List.of(1)).useSavedAddress(true)
                .addressId(2).paymentMethod(PaymentMethod.COD).build();
        when(service.checkout("user-1", request)).thenThrow(new RuntimeException("Insufficient stock"));
        assertThrows(RuntimeException.class, () -> controller.checkout(request, user));
    }

    // Bean validation used by @Valid on checkout
    @ParameterizedTest
    @ValueSource(strings = {"missingItems", "emptyItems", "missingAddressChoice", "missingPayment"})
    void checkoutRejectsMissingRequiredFields(String caseName) {
        var request = CheckoutRequest.builder().cartItemIds(List.of(1)).useSavedAddress(true)
                .addressId(2).paymentMethod(PaymentMethod.COD).build();
        String field;
        switch (caseName) {
            case "missingItems" -> { request.setCartItemIds(null); field = "cartItemIds"; }
            case "emptyItems" -> { request.setCartItemIds(List.of()); field = "cartItemIds"; }
            case "missingAddressChoice" -> { request.setUseSavedAddress(null); field = "useSavedAddress"; }
            default -> { request.setPaymentMethod(null); field = "paymentMethod"; }
        }
        assertTrue(validator.validate(request).stream().anyMatch(v -> v.getPropertyPath().toString().equals(field)));
    }

    // PATCH /orders/{orderId}/cancel
    @ParameterizedTest
    @ValueSource(strings = {"order-1", "order-2"})
    void cancelDelegatesOrder(String id) {
        assertTrue(controller.cancelOrder(id, user).isSuccess());
        verify(service).cancelOrder("user-1", id);
    }

    @Test
    void cancelPropagatesInvalidState() {
        doThrow(new RuntimeException("Cannot cancel")).when(service).cancelOrder("user-1", "order-1");
        assertThrows(RuntimeException.class, () -> controller.cancelOrder("order-1", user));
    }

    // GET /admin/orders
    @Test
    void adminListUsesDefaults() throws Exception {
        when(service.getAllOrdersForAdmin(any())).thenReturn(
                PageableResponse.<List<OrderSummaryForAdminResponse>>builder().items(List.of()).build());
        admin.perform(get("/admin/orders")).andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isArray());
        verify(service).getAllOrdersForAdmin(argThat(r -> r.getPageNum() == 1 && r.getPageSize() == 10));
    }

    @Test
    void adminListPassesFilters() throws Exception {
        when(service.getAllOrdersForAdmin(any())).thenReturn(PageableResponse.<List<OrderSummaryForAdminResponse>>builder().build());
        admin.perform(get("/admin/orders").param("pageNum", "2").param("search", "test").param("status", "PENDING"))
                .andExpect(status().isOk());
        verify(service).getAllOrdersForAdmin(argThat(r -> r.getPageNum() == 2 && "test".equals(r.getSearch())
                && r.getStatus().name().equals("PENDING")));
    }

    @Test
    void adminListPropagatesFailure() throws Exception {
        when(service.getAllOrdersForAdmin(any())).thenThrow(new RuntimeException("Unavailable"));
        admin.perform(get("/admin/orders")).andExpect(status().isBadRequest());
    }

    // GET /admin/orders/{orderId}
    @ParameterizedTest
    @ValueSource(strings = {"order-1", "order-2"})
    void adminDetailReturnsOrder(String id) throws Exception {
        when(service.getOrderDetailForAdmin(id)).thenReturn(OrderDetailResponse.builder().orderId(id).build());
        admin.perform(get("/admin/orders/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderId").value(id));
    }

    @Test
    void adminDetailReportsMissingOrder() throws Exception {
        when(service.getOrderDetailForAdmin("missing")).thenThrow(new RuntimeException("Order not found"));
        admin.perform(get("/admin/orders/missing")).andExpect(status().isBadRequest());
    }

    // PATCH /admin/orders/{orderId}/status
    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "SHIPPING"})
    void adminStatusPassesEnum(String status) throws Exception {
        admin.perform(patch("/admin/orders/order-1/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\"}")).andExpect(status().isOk());
        verify(service).updateOrderStatusForAdmin(eq("order-1"), argThat(r -> r.getStatus().name().equals(status)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":null}"})
    void adminStatusRequiresValue(String body) throws Exception {
        admin.perform(patch("/admin/orders/order-1/status").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
