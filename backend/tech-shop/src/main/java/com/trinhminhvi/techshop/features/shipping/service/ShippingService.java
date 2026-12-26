package com.trinhminhvi.techshop.features.shipping.service;

import java.math.BigDecimal;

import com.trinhminhvi.techshop.features.shipping.dto.request.CreateShipmentRequest;
import com.trinhminhvi.techshop.features.shipping.dto.request.ShippingWebhookRequest;
import com.trinhminhvi.techshop.features.shipping.dto.request.UpdateShipmentStatusRequest;
import com.trinhminhvi.techshop.features.shipping.dto.response.ShipmentResponse;
import com.trinhminhvi.techshop.features.shipping.dto.response.ShippingQuoteResponse;

public interface ShippingService {

    ShippingQuoteResponse getQuote(String city, BigDecimal subtotal);

    ShipmentResponse getShipmentByOrderId(String orderId, String requesterUserId, boolean isAdmin);

    ShipmentResponse createShipmentForOrder(String orderId, CreateShipmentRequest request, String adminEmail);

    ShipmentResponse updateShipmentStatusByAdmin(Integer shipmentId, UpdateShipmentStatusRequest request, String adminEmail);

    ShipmentResponse handleWebhook(String carrierCode, ShippingWebhookRequest request, String rawPayload, String signature);
}
