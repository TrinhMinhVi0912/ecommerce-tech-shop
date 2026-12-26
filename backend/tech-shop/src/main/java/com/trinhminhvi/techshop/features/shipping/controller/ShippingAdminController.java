package com.trinhminhvi.techshop.features.shipping.controller;

import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.features.shipping.dto.request.CreateShipmentRequest;
import com.trinhminhvi.techshop.features.shipping.dto.request.UpdateShipmentStatusRequest;
import com.trinhminhvi.techshop.features.shipping.dto.response.ShipmentResponse;
import com.trinhminhvi.techshop.features.shipping.service.ShippingService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/admin")
@CrossOrigin("*")
@RequiredArgsConstructor
public class ShippingAdminController {

    private final ShippingService shippingService;

    @PostMapping("/orders/{orderId}/shipment")
    public ApiResponse<ShipmentResponse> createShipment(
            @PathVariable String orderId,
            @RequestBody(required = false) CreateShipmentRequest request,
            Authentication authentication) {
        return ApiResponse.success(
                shippingService.createShipmentForOrder(orderId, request, authentication.getName()),
                "Shipment created successfully");
    }

    @PatchMapping("/shipments/{shipmentId}/status")
    public ApiResponse<ShipmentResponse> updateShipmentStatus(
            @PathVariable Integer shipmentId,
            @RequestBody @Validated UpdateShipmentStatusRequest request,
            Authentication authentication) {
        return ApiResponse.success(
                shippingService.updateShipmentStatusByAdmin(shipmentId, request, authentication.getName()),
                "Shipment status updated successfully");
    }
}
