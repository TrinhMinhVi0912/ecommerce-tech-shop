package com.trinhminhvi.techshop.features.inventory.dto.response;

import java.time.LocalDateTime;

import com.trinhminhvi.techshop.features.inventory.enums.LowStockAlertStatus;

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
public class LowStockAlertResponse {
    private Integer alertId;
    private Integer variantId;
    private String sku;
    private Integer currentStock;
    private Integer stockAtTrigger;
    private Integer thresholdAtTrigger;
    private LowStockAlertStatus status;
    private LocalDateTime triggeredAt;
    private LocalDateTime resolvedAt;
}
