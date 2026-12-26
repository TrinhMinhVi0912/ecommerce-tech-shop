package com.trinhminhvi.techshop.features.shipping.adapter;

import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.trinhminhvi.techshop.features.order.entity.Order;

@Component
public class ManualShippingCarrierAdapter implements ShippingCarrierAdapter {

    public static final String CARRIER_CODE = "MANUAL";

    @Override
    public String getCarrierCode() {
        return CARRIER_CODE;
    }

    @Override
    public String createTrackingCode(Order order) {
        String orderPrefix = order.getOrderId() == null
                ? "ORD"
                : order.getOrderId().replace("-", "").substring(0, Math.min(8, order.getOrderId().replace("-", "").length()))
                        .toUpperCase(Locale.ROOT);
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
        return "MAN-" + orderPrefix + "-" + suffix;
    }
}
