package com.trinhminhvi.techshop.features.inventory.dto.request;

import com.trinhminhvi.techshop.features.inventory.enums.InventoryMovementType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class InventoryAdjustmentRequest {

    @NotNull(message = "Variant ID is required")
    private Integer variantId;

    @NotNull(message = "Movement type is required")
    private InventoryMovementType movementType;

    @NotNull(message = "Quantity delta is required")
    private Integer quantityDelta;

    @NotBlank(message = "Reason is required")
    private String reason;

    private String referenceId;
}
