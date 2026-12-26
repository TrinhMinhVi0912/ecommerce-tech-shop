package com.trinhminhvi.techshop.features.shipping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.ForbiddenException;
import com.trinhminhvi.techshop.exception.UnauthorizedException;
import com.trinhminhvi.techshop.features.order.entity.Order;
import com.trinhminhvi.techshop.features.order.enums.OrderStatus;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.shipping.adapter.ManualShippingCarrierAdapter;
import com.trinhminhvi.techshop.features.shipping.dto.request.CreateShipmentRequest;
import com.trinhminhvi.techshop.features.shipping.dto.request.ShippingWebhookRequest;
import com.trinhminhvi.techshop.features.shipping.entity.Shipment;
import com.trinhminhvi.techshop.features.shipping.entity.ShipmentEvent;
import com.trinhminhvi.techshop.features.shipping.enums.ShipmentStatus;
import com.trinhminhvi.techshop.features.shipping.enums.ShippingRegion;
import com.trinhminhvi.techshop.features.shipping.repository.ShipmentEventRepository;
import com.trinhminhvi.techshop.features.shipping.repository.ShipmentRepository;
import com.trinhminhvi.techshop.features.shipping.service.ShippingFeeCalculator;
import com.trinhminhvi.techshop.features.shipping.service.ShippingWebhookVerifier;
import com.trinhminhvi.techshop.features.shipping.service.impl.ShippingServiceImpl;
import com.trinhminhvi.techshop.features.user.entity.User;

@ExtendWith(MockitoExtension.class)
class ShippingServiceTest {

    @Mock
    private ShipmentRepository shipmentRepository;

    @Mock
    private ShipmentEventRepository shipmentEventRepository;

    @Mock
    private OrderRepository orderRepository;

    private ShippingFeeCalculator feeCalculator;
    private ShippingWebhookVerifier webhookVerifier;
    private ShippingServiceImpl shippingService;

    @BeforeEach
    void setUp() {
        feeCalculator = new ShippingFeeCalculator();
        webhookVerifier = new ShippingWebhookVerifier("test-secret-key");
        shippingService = new ShippingServiceImpl(
                shipmentRepository,
                shipmentEventRepository,
                orderRepository,
                feeCalculator,
                webhookVerifier,
                List.of(new ManualShippingCarrierAdapter())
        );
    }

    @Test
    void calculatesRegionalFeesAndFreeThreshold() {
        var hcm = feeCalculator.calculate("TP. Hồ Chí Minh", BigDecimal.valueOf(500_000));
        assertEquals(new BigDecimal("30000"), hcm.fee());
        assertEquals(ShippingRegion.INNER_CITY, hcm.region());
        assertFalse(hcm.freeShippingApplied());

        var hanoi = feeCalculator.calculate("Hà Nội", BigDecimal.valueOf(1_999_999));
        assertEquals(new BigDecimal("30000"), hanoi.fee());
        assertEquals(ShippingRegion.INNER_CITY, hanoi.region());

        var daNang = feeCalculator.calculate("Đà Nẵng", BigDecimal.valueOf(500_000));
        assertEquals(new BigDecimal("45000"), daNang.fee());
        assertEquals(ShippingRegion.PROVINCE, daNang.region());

        var free = feeCalculator.calculate("Đà Nẵng", BigDecimal.valueOf(2_000_000));
        assertEquals(BigDecimal.ZERO, free.fee());
        assertEquals(ShippingRegion.FREE_THRESHOLD, free.region());
        assertTrue(free.freeShippingApplied());
    }

    @Test
    void rejectsInvalidShippingQuoteInputs() {
        assertThrows(BadRequestException.class, () -> feeCalculator.calculate("  ", BigDecimal.TEN));
        assertThrows(BadRequestException.class, () -> feeCalculator.calculate("Hà Nội", BigDecimal.valueOf(-1)));
    }

    @Test
    void verifiesWebhookSignatureConstantTime() {
        String payload = "{\"externalEventId\":\"evt-1\"}";
        String validSignature = webhookVerifier.sign(payload);

        webhookVerifier.verify(payload, validSignature);

        UnauthorizedException badSig = assertThrows(
                UnauthorizedException.class,
                () -> webhookVerifier.verify(payload, "deadbeef")
        );
        assertEquals(ErrorCode.INVALID_SHIPPING_WEBHOOK_SIGNATURE, badSig.getErrorCode());
    }

    @Test
    void createsShipmentSnapshotForProcessingOrder() {
        Order order = sampleOrder("order-12345678", "user-1", OrderStatus.PROCESSING, "TP. Hồ Chí Minh", 1_000_000);
        when(orderRepository.findById(order.getOrderId())).thenReturn(Optional.of(order));
        when(shipmentRepository.existsByOrderOrderId(order.getOrderId())).thenReturn(false);
        when(shipmentRepository.existsByTrackingCodeIgnoreCase(any())).thenReturn(false);
        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(inv -> {
            Shipment s = inv.getArgument(0);
            s.setShipmentId(1);
            return s;
        });
        when(shipmentEventRepository.findAllByShipmentShipmentIdOrderByOccurredAtAscEventIdAsc(1))
                .thenReturn(List.of());

        var res = shippingService.createShipmentForOrder(
                order.getOrderId(),
                CreateShipmentRequest.builder().carrierCode("MANUAL").build(),
                "admin-1"
        );

        assertEquals(ShipmentStatus.CREATED, res.getStatus());
        assertEquals(new BigDecimal("30000"), res.getShippingFee());
        assertEquals(ShippingRegion.INNER_CITY, res.getRegionCode());
        assertEquals("MANUAL", res.getCarrierCode());
        assertTrue(res.getTrackingCode().startsWith("MAN-"));
        verify(shipmentEventRepository).save(any(ShipmentEvent.class));
    }

    @Test
    void rejectsDuplicateShipmentAndDisallowedOrderStatus() {
        Order pendingOrder = sampleOrder("order-pending", "user-1", OrderStatus.PENDING, "Hà Nội", 500_000);
        when(orderRepository.findById("order-pending")).thenReturn(Optional.of(pendingOrder));

        ConflictException statusEx = assertThrows(
                ConflictException.class,
                () -> shippingService.createShipmentForOrder("order-pending", null, "admin-1")
        );
        assertEquals(ErrorCode.CANNOT_CREATE_SHIPMENT_FOR_ORDER_STATUS, statusEx.getErrorCode());

        Order confirmedOrder = sampleOrder("order-conf", "user-1", OrderStatus.CONFIRMED, "Hà Nội", 500_000);
        when(orderRepository.findById("order-conf")).thenReturn(Optional.of(confirmedOrder));
        when(shipmentRepository.existsByOrderOrderId("order-conf")).thenReturn(true);

        ConflictException dupEx = assertThrows(
                ConflictException.class,
                () -> shippingService.createShipmentForOrder("order-conf", null, "admin-1")
        );
        assertEquals(ErrorCode.SHIPMENT_ALREADY_EXISTS, dupEx.getErrorCode());
    }

    @Test
    void duplicateWebhookEventIsIdempotent() {
        Order order = sampleOrder("order-1", "user-1", OrderStatus.SHIPPING, "Hà Nội", 500_000);
        Shipment shipment = Shipment.builder()
                .shipmentId(10)
                .order(order)
                .carrierCode("MANUAL")
                .trackingCode("MAN-TEST-001")
                .shippingFee(new BigDecimal("30000"))
                .regionCode(ShippingRegion.INNER_CITY)
                .status(ShipmentStatus.IN_TRANSIT)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        String raw = "{\"externalEventId\":\"evt-dup\",\"trackingCode\":\"MAN-TEST-001\",\"status\":\"DELIVERED\"}";
        String sig = webhookVerifier.sign(raw);

        when(shipmentRepository.findByTrackingCodeIgnoreCase("MAN-TEST-001")).thenReturn(Optional.of(shipment));
        when(shipmentEventRepository.existsByExternalEventId("evt-dup")).thenReturn(true);
        when(shipmentEventRepository.findAllByShipmentShipmentIdOrderByOccurredAtAscEventIdAsc(10))
                .thenReturn(List.of());

        var res = shippingService.handleWebhook(
                "MANUAL",
                ShippingWebhookRequest.builder()
                        .externalEventId("evt-dup")
                        .trackingCode("MAN-TEST-001")
                        .status(ShipmentStatus.DELIVERED)
                        .build(),
                raw,
                sig
        );

        assertEquals(ShipmentStatus.IN_TRANSIT, res.getStatus());
        verify(shipmentRepository, never()).save(any());
        verify(shipmentEventRepository, never()).save(any());
    }

    @Test
    void webhookRejectsOutOfOrderTransitionAndCancelledOrder() {
        Order deliveredOrder = sampleOrder("order-del", "user-1", OrderStatus.DELIVERED, "Hà Nội", 500_000);
        Shipment deliveredShipment = Shipment.builder()
                .shipmentId(11)
                .order(deliveredOrder)
                .carrierCode("MANUAL")
                .trackingCode("MAN-DEL-001")
                .status(ShipmentStatus.DELIVERED)
                .build();
        String raw1 = "{\"externalEventId\":\"evt-ooo\"}";
        when(shipmentRepository.findByTrackingCodeIgnoreCase("MAN-DEL-001")).thenReturn(Optional.of(deliveredShipment));
        when(shipmentEventRepository.existsByExternalEventId("evt-ooo")).thenReturn(false);

        assertThrows(ConflictException.class, () -> shippingService.handleWebhook(
                "MANUAL",
                ShippingWebhookRequest.builder()
                        .externalEventId("evt-ooo")
                        .trackingCode("MAN-DEL-001")
                        .status(ShipmentStatus.IN_TRANSIT)
                        .build(),
                raw1,
                webhookVerifier.sign(raw1)
        ));

        Order cancelledOrder = sampleOrder("order-can", "user-1", OrderStatus.CANCELLED, "Hà Nội", 500_000);
        Shipment activeShipment = Shipment.builder()
                .shipmentId(12)
                .order(cancelledOrder)
                .carrierCode("MANUAL")
                .trackingCode("MAN-CAN-001")
                .status(ShipmentStatus.READY_TO_PICK)
                .build();
        String raw2 = "{\"externalEventId\":\"evt-can\"}";
        when(shipmentRepository.findByTrackingCodeIgnoreCase("MAN-CAN-001")).thenReturn(Optional.of(activeShipment));
        when(shipmentEventRepository.existsByExternalEventId("evt-can")).thenReturn(false);

        assertThrows(ConflictException.class, () -> shippingService.handleWebhook(
                "MANUAL",
                ShippingWebhookRequest.builder()
                        .externalEventId("evt-can")
                        .trackingCode("MAN-CAN-001")
                        .status(ShipmentStatus.IN_TRANSIT)
                        .build(),
                raw2,
                webhookVerifier.sign(raw2)
        ));
    }

    @Test
    void webhookAdvancesOrderToShippingAndDelivered() {
        Order order = sampleOrder("order-sync", "user-1", OrderStatus.PROCESSING, "Hà Nội", 500_000);
        Shipment shipment = Shipment.builder()
                .shipmentId(20)
                .order(order)
                .carrierCode("MANUAL")
                .trackingCode("MAN-SYNC-001")
                .shippingFee(new BigDecimal("30000"))
                .regionCode(ShippingRegion.INNER_CITY)
                .status(ShipmentStatus.CREATED)
                .build();

        when(shipmentRepository.findByTrackingCodeIgnoreCase("MAN-SYNC-001")).thenReturn(Optional.of(shipment));
        when(shipmentEventRepository.existsByExternalEventId(any())).thenReturn(false);
        when(shipmentEventRepository.findAllByShipmentShipmentIdOrderByOccurredAtAscEventIdAsc(20))
                .thenReturn(List.of());

        String rawInTransit = "{\"externalEventId\":\"evt-1\"}";
        shippingService.handleWebhook(
                "MANUAL",
                ShippingWebhookRequest.builder()
                        .externalEventId("evt-1")
                        .trackingCode("MAN-SYNC-001")
                        .status(ShipmentStatus.IN_TRANSIT)
                        .build(),
                rawInTransit,
                webhookVerifier.sign(rawInTransit)
        );
        assertEquals(OrderStatus.SHIPPING, order.getStatus());
        assertNotNull(shipment.getShippedAt());

        String rawDelivered = "{\"externalEventId\":\"evt-2\"}";
        shippingService.handleWebhook(
                "MANUAL",
                ShippingWebhookRequest.builder()
                        .externalEventId("evt-2")
                        .trackingCode("MAN-SYNC-001")
                        .status(ShipmentStatus.DELIVERED)
                        .build(),
                rawDelivered,
                webhookVerifier.sign(rawDelivered)
        );
        assertEquals(OrderStatus.DELIVERED, order.getStatus());
        assertNotNull(shipment.getDeliveredAt());
    }

    @Test
    void enforcesShipmentOwnershipForNonAdmin() {
        Order order = sampleOrder("order-own", "owner-1", OrderStatus.PROCESSING, "Hà Nội", 500_000);
        when(orderRepository.findById("order-own")).thenReturn(Optional.of(order));

        assertThrows(ForbiddenException.class,
                () -> shippingService.getShipmentByOrderId("order-own", "other-user", false));
    }

    private Order sampleOrder(String id, String userId, OrderStatus status, String city, long total) {
        return Order.builder()
                .orderId(id)
                .user(User.builder().userId(userId).email(userId + "@example.com").build())
                .status(status)
                .receiverName("Nguyen Van A")
                .receiverPhone("0900000000")
                .receiverAddress("123 Le Loi")
                .receiverDistrict("Quan 1")
                .receiverCity(city)
                .totalPrice(BigDecimal.valueOf(total))
                .build();
    }
}
