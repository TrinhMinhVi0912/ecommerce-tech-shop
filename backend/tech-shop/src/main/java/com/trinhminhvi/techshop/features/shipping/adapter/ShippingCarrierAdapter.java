package com.trinhminhvi.techshop.features.shipping.adapter;

import com.trinhminhvi.techshop.features.order.entity.Order;

public interface ShippingCarrierAdapter {
    String getCarrierCode();

    String createTrackingCode(Order order);
}
