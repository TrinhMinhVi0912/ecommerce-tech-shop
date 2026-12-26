package com.trinhminhvi.techshop.features.shipping.dto.request;

import java.time.LocalDateTime;

import com.trinhminhvi.techshop.features.shipping.enums.ShipmentStatus;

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
public class ShippingWebhookRequest {

    @NotBlank(message = "External event ID is required")
    private String externalEventId;

    @NotBlank(message = "Tracking code is required")
    private String trackingCode;

    @NotNull(message = "Shipment status is required")
    private ShipmentStatus status;

    private String description;
    private String location;
    private LocalDateTime occurredAt;
}
