package com.trinhminhvi.techshop.features.shipping.dto.response;

import java.math.BigDecimal;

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
public class ShippingQuoteResponse {
    private String city;
    private BigDecimal subtotal;
    private BigDecimal shippingFee;
    private ShippingRegion regionCode;
    private boolean freeShippingApplied;
    private BigDecimal freeShippingThreshold;
}
