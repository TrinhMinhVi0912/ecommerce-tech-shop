package com.trinhminhvi.techshop.features.shipping.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.trinhminhvi.techshop.features.shipping.enums.ShipmentStatus;
import com.trinhminhvi.techshop.features.shipping.enums.ShippingRegion;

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
public class ShipmentResponse {
    private Integer shipmentId;
    private String orderId;
    private String carrierCode;
    private String trackingCode;
    private BigDecimal shippingFee;
    private ShippingRegion regionCode;
    private String receiverName;
    private String receiverPhone;
    private String receiverAddress;
    private String receiverDistrict;
    private String receiverCity;
    private ShipmentStatus status;
    private LocalDateTime shippedAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<ShipmentEventResponse> events;
}
