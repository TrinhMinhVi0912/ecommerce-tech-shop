package com.trinhminhvi.techshop.features.inventory.service.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.features.inventory.dto.request.InventoryAdjustmentRequest;
import com.trinhminhvi.techshop.features.inventory.dto.request.UpdateLowStockThresholdRequest;
import com.trinhminhvi.techshop.features.inventory.dto.response.InventoryMovementResponse;
import com.trinhminhvi.techshop.features.inventory.dto.response.LowStockAlertResponse;
import com.trinhminhvi.techshop.features.inventory.entity.InventoryMovement;
import com.trinhminhvi.techshop.features.inventory.entity.LowStockAlert;
import com.trinhminhvi.techshop.features.inventory.enums.InventoryMovementType;
import com.trinhminhvi.techshop.features.inventory.enums.LowStockAlertStatus;
import com.trinhminhvi.techshop.features.inventory.repository.InventoryMovementRepository;
import com.trinhminhvi.techshop.features.inventory.repository.LowStockAlertRepository;
import com.trinhminhvi.techshop.features.inventory.service.InventoryService;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class InventoryServiceImpl implements InventoryService {

    private static final int DEFAULT_THRESHOLD = 5;

    private final ProductVariantRepository productVariantRepository;
    private final InventoryMovementRepository movementRepository;
    private final LowStockAlertRepository alertRepository;

    @Override
    @Transactional
    public InventoryMovementResponse adjustStock(InventoryAdjustmentRequest request, String actor) {
        if (request == null || request.getVariantId() == null || request.getMovementType() == null
                || request.getQuantityDelta() == null) {
            throw new BadRequestException(ErrorCode.INVALID_INVENTORY_ADJUSTMENT);
        }

        String reason = request.getReason() != null ? request.getReason().trim() : "";
        if (reason.isEmpty()) {
            throw new BadRequestException(ErrorCode.INVALID_INVENTORY_ADJUSTMENT, "Reason is required for stock changes.");
        }

        int delta = request.getQuantityDelta();
        InventoryMovementType type = request.getMovementType();
        if (type == InventoryMovementType.IMPORT && delta <= 0) {
            throw new BadRequestException(ErrorCode.INVALID_INVENTORY_ADJUSTMENT, "Import quantity must be greater than zero.");
        }
        if (type == InventoryMovementType.ADJUSTMENT && delta == 0) {
            throw new BadRequestException(ErrorCode.INVALID_INVENTORY_ADJUSTMENT, "Adjustment quantity cannot be zero.");
        }
        if (type == InventoryMovementType.ORDER_DEDUCT || type == InventoryMovementType.ORDER_RESTORE) {
            throw new BadRequestException(ErrorCode.INVALID_INVENTORY_ADJUSTMENT, "Order movement types cannot be created manually.");
        }

        ProductVariant variant = lockVariant(request.getVariantId());
        int stockBefore = variant.getStock() != null ? variant.getStock() : 0;
        int stockAfter = stockBefore + delta;
        if (stockAfter < 0) {
            throw new ConflictException(
                    ErrorCode.INSUFFICIENT_STOCK,
                    "Stock cannot become negative. Current stock: " + stockBefore + ", delta: " + delta
            );
        }

        LocalDateTime now = LocalDateTime.now();
        variant.setStock(stockAfter);
        productVariantRepository.save(variant);

        InventoryMovement movement = InventoryMovement.builder()
                .variant(variant)
                .movementType(type)
                .quantityDelta(delta)
                .stockBefore(stockBefore)
                .stockAfter(stockAfter)
                .reason(reason)
                .referenceType(type == InventoryMovementType.IMPORT ? "PO" : "MANUAL")
                .referenceId(request.getReferenceId() != null ? request.getReferenceId().trim() : null)
                .actor(actor != null && !actor.isBlank() ? actor.trim() : "SYSTEM")
                .createdAt(now)
                .build();
        movement = movementRepository.save(movement);

        syncLowStockAlert(variant, stockAfter, now);

        return toMovementResponse(movement);
    }

    @Override
    @Transactional
    public LowStockAlertResponse updateLowStockThreshold(Integer variantId, UpdateLowStockThresholdRequest request) {
        if (request == null || request.getThreshold() == null || request.getThreshold() < 0) {
            throw new BadRequestException(ErrorCode.INVALID_LOW_STOCK_THRESHOLD);
        }

        ProductVariant variant = lockVariant(variantId);
        variant.setLowStockThreshold(request.getThreshold());
        productVariantRepository.save(variant);

        int currentStock = variant.getStock() != null ? variant.getStock() : 0;
        LowStockAlert alert = syncLowStockAlert(variant, currentStock, LocalDateTime.now());
        if (alert == null) {
            return LowStockAlertResponse.builder()
                    .variantId(variant.getVariantId())
                    .sku(variant.getSku())
                    .currentStock(currentStock)
                    .thresholdAtTrigger(variant.getLowStockThreshold())
                    .status(LowStockAlertStatus.RESOLVED)
                    .build();
        }
        return toAlertResponse(alert);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventoryMovementResponse> getMovementsByVariant(Integer variantId) {
        if (!productVariantRepository.existsById(variantId)) {
            throw new NotFoundException(ErrorCode.VARIANT_NOT_FOUND);
        }
        return movementRepository.findAllByVariantVariantIdOrderByCreatedAtDescMovementIdDesc(variantId)
                .stream()
                .map(this::toMovementResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LowStockAlertResponse> getAlerts(LowStockAlertStatus status) {
        LowStockAlertStatus targetStatus = status != null ? status : LowStockAlertStatus.OPEN;
        return alertRepository.findAllByStatusOrderByTriggeredAtDescAlertIdDesc(targetStatus)
                .stream()
                .map(this::toAlertResponse)
                .toList();
    }

    private ProductVariant lockVariant(Integer variantId) {
        List<ProductVariant> locked = productVariantRepository.findAllByIdForUpdate(List.of(variantId));
        if (locked.isEmpty()) {
            throw new NotFoundException(ErrorCode.VARIANT_NOT_FOUND);
        }
        return locked.get(0);
    }

    private LowStockAlert syncLowStockAlert(ProductVariant variant, int currentStock, LocalDateTime now) {
        int threshold = variant.getLowStockThreshold() != null ? variant.getLowStockThreshold() : DEFAULT_THRESHOLD;
        Optional<LowStockAlert> existingOpen = alertRepository.findFirstByVariantVariantIdAndStatus(
                variant.getVariantId(), LowStockAlertStatus.OPEN);

        if (currentStock <= threshold) {
            // Deduplicate: keep existing OPEN alert instead of creating a duplicate
            if (existingOpen.isPresent()) {
                return existingOpen.get();
            }
            LowStockAlert alert = LowStockAlert.builder()
                    .variant(variant)
                    .stockAtTrigger(currentStock)
                    .thresholdAtTrigger(threshold)
                    .status(LowStockAlertStatus.OPEN)
                    .triggeredAt(now)
                    .updatedAt(now)
                    .build();
            return alertRepository.save(alert);
        }

        if (existingOpen.isPresent()) {
            LowStockAlert alert = existingOpen.get();
            alert.setStatus(LowStockAlertStatus.RESOLVED);
            alert.setResolvedAt(now);
            alert.setUpdatedAt(now);
            return alertRepository.save(alert);
        }
        return null;
    }

    private InventoryMovementResponse toMovementResponse(InventoryMovement movement) {
        return InventoryMovementResponse.builder()
                .movementId(movement.getMovementId())
                .variantId(movement.getVariant().getVariantId())
                .sku(movement.getVariant().getSku())
                .movementType(movement.getMovementType())
                .quantityDelta(movement.getQuantityDelta())
                .stockBefore(movement.getStockBefore())
                .stockAfter(movement.getStockAfter())
                .reason(movement.getReason())
                .referenceType(movement.getReferenceType())
                .referenceId(movement.getReferenceId())
                .actor(movement.getActor())
                .createdAt(movement.getCreatedAt())
                .build();
    }

    private LowStockAlertResponse toAlertResponse(LowStockAlert alert) {
        return LowStockAlertResponse.builder()
                .alertId(alert.getAlertId())
                .variantId(alert.getVariant().getVariantId())
                .sku(alert.getVariant().getSku())
                .currentStock(alert.getVariant().getStock())
                .stockAtTrigger(alert.getStockAtTrigger())
                .thresholdAtTrigger(alert.getThresholdAtTrigger())
                .status(alert.getStatus())
                .triggeredAt(alert.getTriggeredAt())
                .resolvedAt(alert.getResolvedAt())
                .build();
    }
}
