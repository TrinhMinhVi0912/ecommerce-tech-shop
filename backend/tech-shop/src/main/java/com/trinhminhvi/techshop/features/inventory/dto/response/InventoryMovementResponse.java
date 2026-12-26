package com.trinhminhvi.techshop.features.inventory.dto.response;

import java.time.LocalDateTime;

import com.trinhminhvi.techshop.features.inventory.enums.InventoryMovementType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryMovementResponse {
    private Integer movementId;
    private Integer variantId;
    private String sku;
    private InventoryMovementType movementType;
    private Integer quantityDelta;
    private Integer stockBefore;
    private Integer stockAfter;
    private String reason;
    private String referenceType;
    private String referenceId;
    private String actor;
    private LocalDateTime createdAt;
}
