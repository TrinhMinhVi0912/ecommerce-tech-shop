package com.trinhminhvi.techshop.features.inventory.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.features.inventory.dto.request.InventoryAdjustmentRequest;
import com.trinhminhvi.techshop.features.inventory.dto.request.UpdateLowStockThresholdRequest;
import com.trinhminhvi.techshop.features.inventory.dto.response.InventoryMovementResponse;
import com.trinhminhvi.techshop.features.inventory.dto.response.LowStockAlertResponse;
import com.trinhminhvi.techshop.features.inventory.enums.LowStockAlertStatus;
import com.trinhminhvi.techshop.features.inventory.service.InventoryService;
import com.trinhminhvi.techshop.security.CustomUserDetails;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/admin/inventory")
@CrossOrigin("*")
@RequiredArgsConstructor
public class InventoryAdminController {

    private final InventoryService inventoryService;

    @PostMapping("/adjust")
    public ApiResponse<InventoryMovementResponse> adjustStock(
            @RequestBody @Validated InventoryAdjustmentRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ApiResponse.success(
                inventoryService.adjustStock(request, currentUser.getUsername()),
                "Inventory adjusted successfully");
    }

    @PatchMapping("/variants/{variantId}/threshold")
    public ApiResponse<LowStockAlertResponse> updateThreshold(
            @PathVariable Integer variantId,
            @RequestBody @Validated UpdateLowStockThresholdRequest request) {
        return ApiResponse.success(
                inventoryService.updateLowStockThreshold(variantId, request),
                "Low stock threshold updated successfully");
    }

    @GetMapping("/variants/{variantId}/movements")
    public ApiResponse<List<InventoryMovementResponse>> getMovements(
            @PathVariable Integer variantId) {
        return ApiResponse.success(
                inventoryService.getMovementsByVariant(variantId),
                "Get inventory movements successfully");
    }

    @GetMapping("/alerts")
    public ApiResponse<List<LowStockAlertResponse>> getAlerts(
            @RequestParam(required = false) LowStockAlertStatus status) {
        return ApiResponse.success(
                inventoryService.getAlerts(status),
                "Get low stock alerts successfully");
    }
}
