package com.trinhminhvi.techshop.features.shipping.controller;

import java.math.BigDecimal;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.features.shipping.dto.request.ShippingWebhookRequest;
import com.trinhminhvi.techshop.features.shipping.dto.response.ShipmentResponse;
import com.trinhminhvi.techshop.features.shipping.dto.response.ShippingQuoteResponse;
import com.trinhminhvi.techshop.features.shipping.service.ShippingService;
import com.trinhminhvi.techshop.security.CustomUserDetails;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;

@RestController
@CrossOrigin("*")
@RequiredArgsConstructor
public class ShippingController {

    private final ShippingService shippingService;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    @GetMapping("/shipping/quote")
    public ApiResponse<ShippingQuoteResponse> getQuote(
            @RequestParam String city,
            @RequestParam BigDecimal subtotal) {
        return ApiResponse.success(
                shippingService.getQuote(city, subtotal),
                "Shipping quote calculated successfully");
    }

    @GetMapping("/orders/{orderId}/shipment")
    public ApiResponse<ShipmentResponse> getOrderShipment(
            @PathVariable String orderId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        boolean isAdmin = currentUser.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return ApiResponse.success(
                shippingService.getShipmentByOrderId(orderId, currentUser.getUserId(), isAdmin),
                "Get shipment successfully");
    }

    @PostMapping("/shipping/webhooks/{carrier}")
    public ApiResponse<ShipmentResponse> handleWebhook(
            @PathVariable String carrier,
            @RequestBody String rawPayload,
            @RequestHeader(value = "X-Shipping-Signature", required = false) String signature) {
        ShippingWebhookRequest request;
        try {
            request = objectMapper.readValue(rawPayload, ShippingWebhookRequest.class);
        } catch (JsonProcessingException ex) {
            throw new BadRequestException(ErrorCode.REQUEST_VALIDATION_FAILED, ex);
        }

        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }

        return ApiResponse.success(
                shippingService.handleWebhook(carrier, request, rawPayload, signature),
                "Webhook processed successfully");
    }
}
