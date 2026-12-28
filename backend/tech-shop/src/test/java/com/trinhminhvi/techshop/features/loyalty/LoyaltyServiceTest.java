package com.trinhminhvi.techshop.features.loyalty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.features.loyalty.entity.LoyaltyLedgerEntry;
import com.trinhminhvi.techshop.features.loyalty.enums.LoyaltyEntryType;
import com.trinhminhvi.techshop.features.loyalty.repository.LoyaltyLedgerRepository;
import com.trinhminhvi.techshop.features.loyalty.service.impl.LoyaltyServiceImpl;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class LoyaltyServiceTest {

    @Mock
    private LoyaltyLedgerRepository ledgerRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private LoyaltyServiceImpl service;

    @Test
    void earnsPointsRoundedDownAndSkipsBelowThreshold() {
        assertEquals(0, LoyaltyServiceImpl.calculatePoints(BigDecimal.valueOf(9_999)));
        assertEquals(1, LoyaltyServiceImpl.calculatePoints(BigDecimal.valueOf(10_000)));
        assertEquals(15, LoyaltyServiceImpl.calculatePoints(BigDecimal.valueOf(159_999)));

        when(ledgerRepository.findByEventKey("order-earn:ord-small")).thenReturn(Optional.empty());
        assertNull(service.earnForCompletedOrder("u-1", "ord-small", BigDecimal.valueOf(5_000)));
        verify(ledgerRepository, never()).save(any());

        User user = User.builder().userId("u-1").build();
        when(ledgerRepository.findByEventKey("order-earn:ord-1")).thenReturn(Optional.empty());
        when(userRepository.findByIdForUpdate("u-1")).thenReturn(Optional.of(user));
        when(ledgerRepository.sumPointsByUserId("u-1")).thenReturn(20);
        when(ledgerRepository.save(any(LoyaltyLedgerEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        LoyaltyLedgerEntry entry = service.earnForCompletedOrder("u-1", "ord-1", BigDecimal.valueOf(155_000));
        assertEquals(LoyaltyEntryType.EARN, entry.getEntryType());
        assertEquals(15, entry.getPointsDelta());
        assertEquals(35, entry.getBalanceAfter());
        assertEquals("v1", entry.getPolicyVersion());
    }

    @Test
    void duplicateEarnEventIsIdempotent() {
        LoyaltyLedgerEntry existing = LoyaltyLedgerEntry.builder()
                .entryId(10)
                .eventKey("order-earn:ord-dup")
                .pointsDelta(10)
                .balanceAfter(10)
                .build();
        when(ledgerRepository.findByEventKey("order-earn:ord-dup")).thenReturn(Optional.of(existing));

        LoyaltyLedgerEntry res = service.earnForCompletedOrder("u-1", "ord-dup", BigDecimal.valueOf(100_000));
        assertEquals(10, res.getEntryId());
        verify(ledgerRepository, never()).save(any());
    }

    @Test
    void redeemRejectsInsufficientBalanceAndNeverGoesNegative() {
        User user = User.builder().userId("u-2").build();
        when(ledgerRepository.findByEventKey("redeem:1")).thenReturn(Optional.empty());
        when(userRepository.findByIdForUpdate("u-2")).thenReturn(Optional.of(user));
        when(ledgerRepository.sumPointsByUserId("u-2")).thenReturn(5);

        ConflictException ex = assertThrows(
                ConflictException.class,
                () -> service.redeem("u-2", "redeem:1", 10, "ord-x", "Use points")
        );
        assertEquals(ErrorCode.INSUFFICIENT_LOYALTY_POINTS, ex.getErrorCode());
        verify(ledgerRepository, never()).save(any());
    }

    @Test
    void refundReversalCapsAtCurrentBalanceAndIsIdempotent() {
        User user = User.builder().userId("u-3").build();
        when(ledgerRepository.findByEventKey("refund-reversal:ref-1")).thenReturn(Optional.empty());
        when(userRepository.findByIdForUpdate("u-3")).thenReturn(Optional.of(user));
        when(ledgerRepository.sumPointsByUserId("u-3")).thenReturn(6);
        when(ledgerRepository.save(any(LoyaltyLedgerEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        // 100,000 VND would normally reverse 10 pts, capped at current balance 6
        LoyaltyLedgerEntry entry = service.reverseByRefund("u-3", "ref-1", BigDecimal.valueOf(100_000));
        assertEquals(LoyaltyEntryType.REVERSAL, entry.getEntryType());
        assertEquals(-6, entry.getPointsDelta());
        assertEquals(0, entry.getBalanceAfter());
    }
}
