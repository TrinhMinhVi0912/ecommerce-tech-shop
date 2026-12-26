package com.trinhminhvi.techshop.features.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.features.inventory.dto.request.InventoryAdjustmentRequest;
import com.trinhminhvi.techshop.features.inventory.dto.request.UpdateLowStockThresholdRequest;
import com.trinhminhvi.techshop.features.inventory.entity.InventoryMovement;
import com.trinhminhvi.techshop.features.inventory.entity.LowStockAlert;
import com.trinhminhvi.techshop.features.inventory.enums.InventoryMovementType;
import com.trinhminhvi.techshop.features.inventory.enums.LowStockAlertStatus;
import com.trinhminhvi.techshop.features.inventory.repository.InventoryMovementRepository;
import com.trinhminhvi.techshop.features.inventory.repository.LowStockAlertRepository;
import com.trinhminhvi.techshop.features.inventory.service.impl.InventoryServiceImpl;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private ProductVariantRepository productVariantRepository;

    @Mock
    private InventoryMovementRepository movementRepository;

    @Mock
    private LowStockAlertRepository alertRepository;

    @InjectMocks
    private InventoryServiceImpl inventoryService;

    @Test
    void importCreatesMovementAndResolvesExistingLowStockAlert() {
        ProductVariant variant = ProductVariant.builder()
                .variantId(1)
                .sku("SKU-LAP-01")
                .stock(3)
                .lowStockThreshold(5)
                .build();
        LowStockAlert openAlert = LowStockAlert.builder()
                .alertId(99)
                .variant(variant)
                .status(LowStockAlertStatus.OPEN)
                .stockAtTrigger(3)
                .thresholdAtTrigger(5)
                .triggeredAt(LocalDateTime.now().minusHours(2))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .build();

        when(productVariantRepository.findAllByIdForUpdate(List.of(1))).thenReturn(List.of(variant));
        when(movementRepository.save(any(InventoryMovement.class))).thenAnswer(inv -> inv.getArgument(0));
        when(alertRepository.findFirstByVariantVariantIdAndStatus(1, LowStockAlertStatus.OPEN))
                .thenReturn(Optional.of(openAlert));

        var res = inventoryService.adjustStock(
                InventoryAdjustmentRequest.builder()
                        .variantId(1)
                        .movementType(InventoryMovementType.IMPORT)
                        .quantityDelta(10)
                        .reason("Restock PO-2026-01")
                        .referenceId("PO-2026-01")
                        .build(),
                "admin-user"
        );

        assertEquals(13, variant.getStock());
        assertEquals(3, res.getStockBefore());
        assertEquals(13, res.getStockAfter());
        assertEquals("admin-user", res.getActor());
        assertEquals(LowStockAlertStatus.RESOLVED, openAlert.getStatus());
        assertNotNull(openAlert.getResolvedAt());
        verify(alertRepository).save(openAlert);
    }

    @Test
    void negativeAdjustmentTriggersLowStockAlertAndDeduplicatesRepeats() {
        ProductVariant variant = ProductVariant.builder()
                .variantId(2)
                .sku("SKU-LAP-02")
                .stock(7)
                .lowStockThreshold(5)
                .build();

        when(productVariantRepository.findAllByIdForUpdate(List.of(2))).thenReturn(List.of(variant));
        when(movementRepository.save(any(InventoryMovement.class))).thenAnswer(inv -> inv.getArgument(0));
        when(alertRepository.findFirstByVariantVariantIdAndStatus(2, LowStockAlertStatus.OPEN))
                .thenReturn(Optional.empty());

        inventoryService.adjustStock(
                InventoryAdjustmentRequest.builder()
                        .variantId(2)
                        .movementType(InventoryMovementType.ADJUSTMENT)
                        .quantityDelta(-3)
                        .reason("Damaged unit")
                        .build(),
                "admin-user"
        );

        assertEquals(4, variant.getStock());
        ArgumentCaptor<LowStockAlert> alertCaptor = ArgumentCaptor.forClass(LowStockAlert.class);
        verify(alertRepository).save(alertCaptor.capture());
        assertEquals(LowStockAlertStatus.OPEN, alertCaptor.getValue().getStatus());
        assertEquals(4, alertCaptor.getValue().getStockAtTrigger());

        // Second adjustment while still <= threshold must NOT save a new duplicate alert
        LowStockAlert existing = alertCaptor.getValue();
        when(alertRepository.findFirstByVariantVariantIdAndStatus(2, LowStockAlertStatus.OPEN))
                .thenReturn(Optional.of(existing));

        inventoryService.adjustStock(
                InventoryAdjustmentRequest.builder()
                        .variantId(2)
                        .movementType(InventoryMovementType.ADJUSTMENT)
                        .quantityDelta(-1)
                        .reason("Inventory count correction")
                        .build(),
                "admin-user"
        );

        assertEquals(3, variant.getStock());
        // save() was only called once (during the first trigger)
        verify(alertRepository).save(existing);
    }

    @Test
    void rejectsAdjustmentCausingNegativeStockWithoutPersisting() {
        ProductVariant variant = ProductVariant.builder()
                .variantId(3)
                .sku("SKU-LAP-03")
                .stock(2)
                .lowStockThreshold(5)
                .build();

        when(productVariantRepository.findAllByIdForUpdate(List.of(3))).thenReturn(List.of(variant));

        ConflictException ex = assertThrows(ConflictException.class, () -> inventoryService.adjustStock(
                InventoryAdjustmentRequest.builder()
                        .variantId(3)
                        .movementType(InventoryMovementType.ADJUSTMENT)
                        .quantityDelta(-5)
                        .reason("Over-deduct test")
                        .build(),
                "admin-user"
        ));

        assertEquals(ErrorCode.INSUFFICIENT_STOCK, ex.getErrorCode());
        assertEquals(2, variant.getStock());
        verify(productVariantRepository, never()).save(any());
        verify(movementRepository, never()).save(any());
        verify(alertRepository, never()).save(any());
    }

    @Test
    void rejectsInvalidAdjustmentInputsAndThreshold() {
        assertThrows(BadRequestException.class, () -> inventoryService.adjustStock(
                InventoryAdjustmentRequest.builder()
                        .variantId(1)
                        .movementType(InventoryMovementType.IMPORT)
                        .quantityDelta(0)
                        .reason("Invalid import")
                        .build(),
                "admin"
        ));

        assertThrows(BadRequestException.class, () -> inventoryService.adjustStock(
                InventoryAdjustmentRequest.builder()
                        .variantId(1)
                        .movementType(InventoryMovementType.ADJUSTMENT)
                        .quantityDelta(-1)
                        .reason("   ")
                        .build(),
                "admin"
        ));

        assertThrows(BadRequestException.class, () -> inventoryService.adjustStock(
                InventoryAdjustmentRequest.builder()
                        .variantId(1)
                        .movementType(InventoryMovementType.ORDER_DEDUCT)
                        .quantityDelta(-1)
                        .reason("Manual order deduct disallowed")
                        .build(),
                "admin"
        ));

        assertThrows(BadRequestException.class, () -> inventoryService.updateLowStockThreshold(
                1,
                UpdateLowStockThresholdRequest.builder().threshold(-1).build()
        ));
    }
}
