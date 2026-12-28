package com.trinhminhvi.techshop.features.loyalty.dto.response;

import java.time.LocalDateTime;
import java.util.List;

import com.trinhminhvi.techshop.features.loyalty.enums.LoyaltyEntryType;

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
public class LoyaltySummaryResponse {
    private int balance;
    private String policyVersion;
    private int vndPerPoint;
    private List<LoyaltyEntryResponse> history;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoyaltyEntryResponse {
        private Integer entryId;
        private String eventKey;
        private LoyaltyEntryType entryType;
        private Integer pointsDelta;
        private Integer balanceAfter;
        private String policyVersion;
        private String referenceType;
        private String referenceId;
        private String description;
        private LocalDateTime createdAt;
    }
}
