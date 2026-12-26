package com.trinhminhvi.techshop.features.shipping.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.ForbiddenException;
import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.features.order.entity.Order;
import com.trinhminhvi.techshop.features.order.enums.OrderStatus;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.shipping.adapter.ManualShippingCarrierAdapter;
import com.trinhminhvi.techshop.features.shipping.adapter.ShippingCarrierAdapter;
import com.trinhminhvi.techshop.features.shipping.dto.request.CreateShipmentRequest;
import com.trinhminhvi.techshop.features.shipping.dto.request.ShippingWebhookRequest;
import com.trinhminhvi.techshop.features.shipping.dto.request.UpdateShipmentStatusRequest;
import com.trinhminhvi.techshop.features.shipping.dto.response.ShipmentEventResponse;
import com.trinhminhvi.techshop.features.shipping.dto.response.ShipmentResponse;
import com.trinhminhvi.techshop.features.shipping.dto.response.ShippingQuoteResponse;
import com.trinhminhvi.techshop.features.shipping.entity.Shipment;
import com.trinhminhvi.techshop.features.shipping.entity.ShipmentEvent;
import com.trinhminhvi.techshop.features.shipping.enums.ShipmentEventSource;
import com.trinhminhvi.techshop.features.shipping.enums.ShipmentStatus;
import com.trinhminhvi.techshop.features.shipping.repository.ShipmentEventRepository;
import com.trinhminhvi.techshop.features.shipping.repository.ShipmentRepository;
import com.trinhminhvi.techshop.features.shipping.service.ShippingFeeCalculator;
import com.trinhminhvi.techshop.features.shipping.service.ShippingService;
import com.trinhminhvi.techshop.features.shipping.service.ShippingWebhookVerifier;

@Service
public class ShippingServiceImpl implements ShippingService {

    private static final Set<OrderStatus> ALLOWED_ORDER_STATUSES_FOR_SHIPMENT = Set.of(
            OrderStatus.CONFIRMED,
            OrderStatus.PROCESSING
    );

    private final ShipmentRepository shipmentRepository;
    private final ShipmentEventRepository shipmentEventRepository;
    private final OrderRepository orderRepository;
    private final ShippingFeeCalculator feeCalculator;
    private final ShippingWebhookVerifier webhookVerifier;
    private final Map<String, ShippingCarrierAdapter> carrierAdapters;

    public ShippingServiceImpl(
            ShipmentRepository shipmentRepository,
            ShipmentEventRepository shipmentEventRepository,
            OrderRepository orderRepository,
            ShippingFeeCalculator feeCalculator,
            ShippingWebhookVerifier webhookVerifier,
            List<ShippingCarrierAdapter> adapters) {
        this.shipmentRepository = shipmentRepository;
        this.shipmentEventRepository = shipmentEventRepository;
        this.orderRepository = orderRepository;
        this.feeCalculator = feeCalculator;
        this.webhookVerifier = webhookVerifier;
        this.carrierAdapters = adapters.stream()
                .collect(Collectors.toMap(
                        a -> a.getCarrierCode().toUpperCase(Locale.ROOT),
                        Function.identity()
                ));
    }

    @Override
    public ShippingQuoteResponse getQuote(String city, BigDecimal subtotal) {
        ShippingFeeCalculator.QuoteResult quote = feeCalculator.calculate(city, subtotal);
        return ShippingQuoteResponse.builder()
                .city(city.trim())
                .subtotal(subtotal)
                .shippingFee(quote.fee())
                .regionCode(quote.region())
                .freeShippingApplied(quote.freeShippingApplied())
                .freeShippingThreshold(ShippingFeeCalculator.FREE_SHIPPING_THRESHOLD)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ShipmentResponse getShipmentByOrderId(String orderId, String requesterUserId, boolean isAdmin) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORDER_NOT_FOUND));

        if (!isAdmin && (order.getUser() == null || !order.getUser().getUserId().equals(requesterUserId))) {
            throw new ForbiddenException(ErrorCode.ACCESS_DENIED);
        }

        Shipment shipment = shipmentRepository.findByOrderOrderId(orderId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.SHIPMENT_NOT_FOUND));

        return toResponse(shipment);
    }

    @Override
    @Transactional
    public ShipmentResponse createShipmentForOrder(String orderId, CreateShipmentRequest request, String adminEmail) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORDER_NOT_FOUND));

        if (!ALLOWED_ORDER_STATUSES_FOR_SHIPMENT.contains(order.getStatus())) {
            throw new ConflictException(ErrorCode.CANNOT_CREATE_SHIPMENT_FOR_ORDER_STATUS);
        }

        if (shipmentRepository.existsByOrderOrderId(orderId)) {
            throw new ConflictException(ErrorCode.SHIPMENT_ALREADY_EXISTS);
        }

        String requestedCarrier = (request != null && request.getCarrierCode() != null && !request.getCarrierCode().isBlank())
                ? request.getCarrierCode().trim().toUpperCase(Locale.ROOT)
                : ManualShippingCarrierAdapter.CARRIER_CODE;

        ShippingCarrierAdapter adapter = carrierAdapters.get(requestedCarrier);
        if (adapter == null) {
            throw new BadRequestException(ErrorCode.UNSUPPORTED_SHIPPING_CARRIER, "Unsupported carrier: " + requestedCarrier);
        }

        String trackingCode = (request != null && request.getTrackingCode() != null && !request.getTrackingCode().isBlank())
                ? request.getTrackingCode().trim()
                : adapter.createTrackingCode(order);

        if (shipmentRepository.existsByTrackingCodeIgnoreCase(trackingCode)) {
            throw new ConflictException(ErrorCode.DATA_CONSTRAINT_CONFLICT, "Tracking code already exists: " + trackingCode);
        }

        BigDecimal baseAmount = order.getTotalPrice() != null ? order.getTotalPrice() : BigDecimal.ZERO;
        ShippingFeeCalculator.QuoteResult quote = feeCalculator.calculate(order.getReceiverCity(), baseAmount);
        LocalDateTime now = LocalDateTime.now();

        Shipment shipment = Shipment.builder()
                .order(order)
                .carrierCode(requestedCarrier)
                .trackingCode(trackingCode)
                .shippingFee(quote.fee())
                .regionCode(quote.region())
                .receiverName(order.getReceiverName())
                .receiverPhone(order.getReceiverPhone())
                .receiverAddress(order.getReceiverAddress())
                .receiverDistrict(order.getReceiverDistrict())
                .receiverCity(order.getReceiverCity())
                .status(ShipmentStatus.CREATED)
                .createdAt(now)
                .updatedAt(now)
                .build();
        shipment = shipmentRepository.save(shipment);

        String description = (request != null && request.getNote() != null && !request.getNote().isBlank())
                ? request.getNote().trim()
                : "Shipment created via " + requestedCarrier;

        ShipmentEvent event = ShipmentEvent.builder()
                .shipment(shipment)
                .status(ShipmentStatus.CREATED)
                .description(description)
                .source(ShipmentEventSource.ADMIN)
                .actor(adminEmail)
                .occurredAt(now)
                .createdAt(now)
                .build();
        shipmentEventRepository.save(event);

        return toResponse(shipment);
    }

    @Override
    @Transactional
    public ShipmentResponse updateShipmentStatusByAdmin(
            Integer shipmentId,
            UpdateShipmentStatusRequest request,
            String adminEmail) {
        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.SHIPMENT_NOT_FOUND));

        applyStatusTransition(
                shipment,
                request.getStatus(),
                request.getDescription(),
                request.getLocation(),
                ShipmentEventSource.ADMIN,
                adminEmail,
                null,
                LocalDateTime.now()
        );

        return toResponse(shipment);
    }

    @Override
    @Transactional
    public ShipmentResponse handleWebhook(
            String carrierCode,
            ShippingWebhookRequest request,
            String rawPayload,
            String signature) {
        String normalizedCarrier = carrierCode.trim().toUpperCase(Locale.ROOT);
        if (!carrierAdapters.containsKey(normalizedCarrier)) {
            throw new BadRequestException(ErrorCode.UNSUPPORTED_SHIPPING_CARRIER, "Unsupported carrier: " + normalizedCarrier);
        }

        webhookVerifier.verify(rawPayload, signature);

        Shipment shipment = shipmentRepository.findByTrackingCodeIgnoreCase(request.getTrackingCode().trim())
                .orElseThrow(() -> new NotFoundException(ErrorCode.SHIPMENT_NOT_FOUND));

        if (!shipment.getCarrierCode().equalsIgnoreCase(normalizedCarrier)) {
            throw new BadRequestException(ErrorCode.UNSUPPORTED_SHIPPING_CARRIER, "Tracking code does not belong to carrier: " + normalizedCarrier);
        }

        // Idempotency check: duplicate webhook event returns current state cleanly
        String externalEventId = request.getExternalEventId().trim();
        if (shipmentEventRepository.existsByExternalEventId(externalEventId)) {
            return toResponse(shipment);
        }

        LocalDateTime occurredAt = request.getOccurredAt() != null ? request.getOccurredAt() : LocalDateTime.now();
        applyStatusTransition(
                shipment,
                request.getStatus(),
                request.getDescription(),
                request.getLocation(),
                ShipmentEventSource.WEBHOOK,
                normalizedCarrier,
                externalEventId,
                occurredAt
        );

        return toResponse(shipment);
    }

    private void applyStatusTransition(
            Shipment shipment,
            ShipmentStatus nextStatus,
            String description,
            String location,
            ShipmentEventSource source,
            String actor,
            String externalEventId,
            LocalDateTime occurredAt) {
        Order order = shipment.getOrder();
        if (order != null && order.getStatus() == OrderStatus.CANCELLED && nextStatus != ShipmentStatus.CANCELLED) {
            throw new ConflictException(ErrorCode.INVALID_SHIPMENT_STATUS_TRANSITION, "Cannot advance shipment for a cancelled order.");
        }

        if (shipment.getStatus() != nextStatus && !shipment.getStatus().canTransitionTo(nextStatus)) {
            throw new ConflictException(
                    ErrorCode.INVALID_SHIPMENT_STATUS_TRANSITION,
                    "Cannot transition shipment from " + shipment.getStatus() + " to " + nextStatus
            );
        }

        LocalDateTime now = LocalDateTime.now();
        shipment.setStatus(nextStatus);
        shipment.setUpdatedAt(now);

        if (nextStatus == ShipmentStatus.IN_TRANSIT && shipment.getShippedAt() == null) {
            shipment.setShippedAt(occurredAt);
        }
        if (nextStatus == ShipmentStatus.DELIVERED && shipment.getDeliveredAt() == null) {
            shipment.setDeliveredAt(occurredAt);
        }
        shipmentRepository.save(shipment);

        // Keep Order status synchronized when advancing forward
        if (order != null) {
            if (nextStatus == ShipmentStatus.IN_TRANSIT && order.getStatus() == OrderStatus.PROCESSING) {
                order.setStatus(OrderStatus.SHIPPING);
                order.setUpdatedAt(now);
                orderRepository.save(order);
            } else if (nextStatus == ShipmentStatus.DELIVERED && order.getStatus() == OrderStatus.SHIPPING) {
                order.setStatus(OrderStatus.DELIVERED);
                order.setUpdatedAt(now);
                orderRepository.save(order);
            }
        }

        ShipmentEvent event = ShipmentEvent.builder()
                .shipment(shipment)
                .status(nextStatus)
                .description(description)
                .location(location)
                .source(source)
                .actor(actor)
                .externalEventId(externalEventId)
                .occurredAt(occurredAt)
                .createdAt(now)
                .build();
        shipmentEventRepository.save(event);
    }

    private ShipmentResponse toResponse(Shipment shipment) {
        List<ShipmentEventResponse> events = shipmentEventRepository
                .findAllByShipmentShipmentIdOrderByOccurredAtAscEventIdAsc(shipment.getShipmentId())
                .stream()
                .map(e -> ShipmentEventResponse.builder()
                        .eventId(e.getEventId())
                        .status(e.getStatus())
                        .description(e.getDescription())
                        .location(e.getLocation())
                        .source(e.getSource())
                        .actor(e.getActor())
                        .externalEventId(e.getExternalEventId())
                        .occurredAt(e.getOccurredAt())
                        .build())
                .toList();

        return ShipmentResponse.builder()
                .shipmentId(shipment.getShipmentId())
                .orderId(shipment.getOrder().getOrderId())
                .carrierCode(shipment.getCarrierCode())
                .trackingCode(shipment.getTrackingCode())
                .shippingFee(shipment.getShippingFee())
                .regionCode(shipment.getRegionCode())
                .receiverName(shipment.getReceiverName())
                .receiverPhone(shipment.getReceiverPhone())
                .receiverAddress(shipment.getReceiverAddress())
                .receiverDistrict(shipment.getReceiverDistrict())
                .receiverCity(shipment.getReceiverCity())
                .status(shipment.getStatus())
                .shippedAt(shipment.getShippedAt())
                .deliveredAt(shipment.getDeliveredAt())
                .createdAt(shipment.getCreatedAt())
                .updatedAt(shipment.getUpdatedAt())
                .events(events)
                .build();
    }
}
