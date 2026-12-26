package com.trinhminhvi.techshop.features.payment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.trinhminhvi.techshop.features.order.entity.Order;
import com.trinhminhvi.techshop.features.order.enums.OrderStatus;
import com.trinhminhvi.techshop.features.order.enums.PaymentMethod;
import com.trinhminhvi.techshop.features.order.enums.PaymentStatus;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.payment.config.VNPayConfig;
import com.trinhminhvi.techshop.features.payment.entity.Payment;
import com.trinhminhvi.techshop.features.payment.helper.VnPayHelper;
import com.trinhminhvi.techshop.features.payment.repository.PaymentRepository;
import com.trinhminhvi.techshop.features.payment.service.impl.PaymentServiceImpl;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

class PaymentCancelledOrderCallbackTest {
    private final UserRepository users = org.mockito.Mockito.mock(UserRepository.class);
    private final OrderRepository orders = org.mockito.Mockito.mock(OrderRepository.class);
    private final PaymentRepository payments = org.mockito.Mockito.mock(PaymentRepository.class);
    private final VNPayConfig config = org.mockito.Mockito.mock(VNPayConfig.class);
    private final VnPayHelper helper = org.mockito.Mockito.mock(VnPayHelper.class);
    private final PaymentServiceImpl service = new PaymentServiceImpl(users, orders, payments, config, helper);

    @Test
    void successfulCallbackAfterCancellationRecordsRefundPendingAndKeepsOrderCancelled() {
        var order = Order.builder().orderId("cancelled-order").status(OrderStatus.CANCELLED).build();
        var payment = Payment.builder().order(order).method(PaymentMethod.VNPAY)
                .status(PaymentStatus.PENDING).amount(BigDecimal.TEN).build();
        var params = new HashMap<>(Map.of(
                "vnp_TxnRef", "cancelled-order",
                "vnp_ResponseCode", "00",
                "vnp_TransactionNo", "transaction-123",
                "vnp_SecureHash", "valid-signature"));
        when(helper.validateSignature(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(true);
        when(config.getHashSecret()).thenReturn("test-secret");
        when(payments.findByOrderOrderId("cancelled-order")).thenReturn(Optional.of(payment));

        var response = service.handleVnPayIpn(params);

        assertEquals("00", response.getRspCode());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(PaymentStatus.REFUND_PENDING, payment.getStatus());
        assertEquals("transaction-123", payment.getTransactionId());
        assertEquals("00", payment.getResponseCode());
        assertNotNull(payment.getPaidAt());
        verify(orders).save(order);
        verify(payments).save(payment);
    }
}
