package com.trinhminhvi.techshop.features.loyalty.service;

import java.math.BigDecimal;

import com.trinhminhvi.techshop.features.loyalty.dto.response.LoyaltySummaryResponse;
import com.trinhminhvi.techshop.features.loyalty.entity.LoyaltyLedgerEntry;

public interface LoyaltyService {

    LoyaltyLedgerEntry earnForCompletedOrder(String userId, String orderId, BigDecimal eligibleAmount);

    LoyaltyLedgerEntry redeem(String userId, String eventKey, int points, String referenceId, String description);

    LoyaltyLedgerEntry reverseByRefund(String userId, String refundReferenceId, BigDecimal refundedAmount);

    LoyaltySummaryResponse getSummary(String userId);
}
