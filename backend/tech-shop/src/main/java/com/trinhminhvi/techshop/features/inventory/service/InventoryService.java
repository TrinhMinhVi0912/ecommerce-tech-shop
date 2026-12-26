package com.trinhminhvi.techshop.features.inventory.service;

import java.util.List;

import com.trinhminhvi.techshop.features.inventory.dto.request.InventoryAdjustmentRequest;
import com.trinhminhvi.techshop.features.inventory.dto.request.UpdateLowStockThresholdRequest;
import com.trinhminhvi.techshop.features.inventory.dto.response.InventoryMovementResponse;
import com.trinhminhvi.techshop.features.inventory.dto.response.LowStockAlertResponse;
import com.trinhminhvi.techshop.features.inventory.enums.LowStockAlertStatus;

public interface InventoryService {

    InventoryMovementResponse adjustStock(InventoryAdjustmentRequest request, String actor);

    LowStockAlertResponse updateLowStockThreshold(Integer variantId, UpdateLowStockThresholdRequest request);

    List<InventoryMovementResponse> getMovementsByVariant(Integer variantId);

    List<LowStockAlertResponse> getAlerts(LowStockAlertStatus status);
}
