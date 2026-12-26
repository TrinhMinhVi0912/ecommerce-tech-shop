package com.trinhminhvi.techshop.features.shipping.dto.response;

import java.time.LocalDateTime;

import com.trinhminhvi.techshop.features.shipping.enums.ShipmentEventSource;
import com.trinhminhvi.techshop.features.shipping.enums.ShipmentStatus;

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
public class ShipmentEventResponse {
    private Integer eventId;
    private ShipmentStatus status;
    private String description;
    private String location;
    private ShipmentEventSource source;
    private String actor;
    private String externalEventId;
    private LocalDateTime occurredAt;
}
