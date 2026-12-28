package com.trinhminhvi.techshop.features.loyalty.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.features.loyalty.dto.response.LoyaltySummaryResponse;
import com.trinhminhvi.techshop.features.loyalty.entity.LoyaltyLedgerEntry;
import com.trinhminhvi.techshop.features.loyalty.enums.LoyaltyEntryType;
import com.trinhminhvi.techshop.features.loyalty.repository.LoyaltyLedgerRepository;
import com.trinhminhvi.techshop.features.loyalty.service.LoyaltyService;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class LoyaltyServiceImpl implements LoyaltyService {

    public static final String POLICY_VERSION = "v1";
    public static final int VND_PER_POINT = 10_000;
    private static final BigDecimal VND_PER_POINT_BD = BigDecimal.valueOf(VND_PER_POINT);

    private final LoyaltyLedgerRepository ledgerRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public LoyaltyLedgerEntry earnForCompletedOrder(String userId, String orderId, BigDecimal eligibleAmount) {
        if (orderId == null || orderId.isBlank() || eligibleAmount == null || eligibleAmount.signum() < 0) {
            throw new BadRequestException(ErrorCode.INVALID_LOYALTY_POINTS_INPUT);
        }

        String eventKey = "order-earn:" + orderId.trim();
        Optional<LoyaltyLedgerEntry> existing = ledgerRepository.findByEventKey(eventKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        int points = calculatePoints(eligibleAmount);
        if (points <= 0) {
            return null;
        }

        User user = lockUser(userId);
        int balance = ledgerRepository.sumPointsByUserId(userId);
        int newBalance = balance + points;

        LoyaltyLedgerEntry entry = LoyaltyLedgerEntry.builder()
                .user(user)
                .eventKey(eventKey)
                .entryType(LoyaltyEntryType.EARN)
                .pointsDelta(points)
                .balanceAfter(newBalance)
                .policyVersion(POLICY_VERSION)
                .referenceType("ORDER")
                .referenceId(orderId.trim())
                .description("Earned points from completed order #" + orderId.trim())
                .createdAt(LocalDateTime.now())
                .build();
        return ledgerRepository.save(entry);
    }

    @Override
    @Transactional
    public LoyaltyLedgerEntry redeem(String userId, String eventKey, int points, String referenceId, String description) {
        if (eventKey == null || eventKey.isBlank() || points <= 0) {
            throw new BadRequestException(ErrorCode.INVALID_LOYALTY_POINTS_INPUT);
        }

        String trimmedKey = eventKey.trim();
        Optional<LoyaltyLedgerEntry> existing = ledgerRepository.findByEventKey(trimmedKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        User user = lockUser(userId);
        int balance = ledgerRepository.sumPointsByUserId(userId);
        if (balance < points) {
            throw new ConflictException(ErrorCode.INSUFFICIENT_LOYALTY_POINTS);
        }

        LoyaltyLedgerEntry entry = LoyaltyLedgerEntry.builder()
                .user(user)
                .eventKey(trimmedKey)
                .entryType(LoyaltyEntryType.REDEEM)
                .pointsDelta(-points)
                .balanceAfter(balance - points)
                .policyVersion(POLICY_VERSION)
                .referenceType("ORDER")
                .referenceId(referenceId != null ? referenceId.trim() : null)
                .description(description != null && !description.isBlank() ? description.trim() : "Redeemed loyalty points")
                .createdAt(LocalDateTime.now())
                .build();
        return ledgerRepository.save(entry);
    }

    @Override
    @Transactional
    public LoyaltyLedgerEntry reverseByRefund(String userId, String refundReferenceId, BigDecimal refundedAmount) {
        if (refundReferenceId == null || refundReferenceId.isBlank()
                || refundedAmount == null || refundedAmount.signum() < 0) {
            throw new BadRequestException(ErrorCode.INVALID_LOYALTY_POINTS_INPUT);
        }

        String eventKey = "refund-reversal:" + refundReferenceId.trim();
        Optional<LoyaltyLedgerEntry> existing = ledgerRepository.findByEventKey(eventKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        User user = lockUser(userId);
        int balance = ledgerRepository.sumPointsByUserId(userId);
        int rawReverse = calculatePoints(refundedAmount);
        // Never allow balance to go negative on reversal
        int pointsToReverse = Math.min(rawReverse, Math.max(0, balance));
        if (pointsToReverse <= 0) {
            return null;
        }

        LoyaltyLedgerEntry entry = LoyaltyLedgerEntry.builder()
                .user(user)
                .eventKey(eventKey)
                .entryType(LoyaltyEntryType.REVERSAL)
                .pointsDelta(-pointsToReverse)
                .balanceAfter(balance - pointsToReverse)
                .policyVersion(POLICY_VERSION)
                .referenceType("REFUND")
                .referenceId(refundReferenceId.trim())
                .description("Reversed points for refund #" + refundReferenceId.trim())
                .createdAt(LocalDateTime.now())
                .build();
        return ledgerRepository.save(entry);
    }

    @Override
    @Transactional(readOnly = true)
    public LoyaltySummaryResponse getSummary(String userId) {
        if (!userRepository.existsById(userId)) {
            throw new NotFoundException(ErrorCode.USER_NOT_FOUND);
        }
        int balance = Math.max(0, ledgerRepository.sumPointsByUserId(userId));
        List<LoyaltySummaryResponse.LoyaltyEntryResponse> history = ledgerRepository
                .findAllByUserUserIdOrderByCreatedAtDescEntryIdDesc(userId)
                .stream()
                .map(e -> LoyaltySummaryResponse.LoyaltyEntryResponse.builder()
                        .entryId(e.getEntryId())
                        .eventKey(e.getEventKey())
                        .entryType(e.getEntryType())
                        .pointsDelta(e.getPointsDelta())
                        .balanceAfter(e.getBalanceAfter())
                        .policyVersion(e.getPolicyVersion())
                        .referenceType(e.getReferenceType())
                        .referenceId(e.getReferenceId())
                        .description(e.getDescription())
                        .createdAt(e.getCreatedAt())
                        .build())
                .toList();

        return LoyaltySummaryResponse.builder()
                .balance(balance)
                .policyVersion(POLICY_VERSION)
                .vndPerPoint(VND_PER_POINT)
                .history(history)
                .build();
    }

    public static int calculatePoints(BigDecimal amountVnd) {
        if (amountVnd == null || amountVnd.signum() <= 0) {
            return 0;
        }
        return amountVnd.divide(VND_PER_POINT_BD, 0, RoundingMode.DOWN).intValue();
    }

    private User lockUser(String userId) {
        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));
    }
}
