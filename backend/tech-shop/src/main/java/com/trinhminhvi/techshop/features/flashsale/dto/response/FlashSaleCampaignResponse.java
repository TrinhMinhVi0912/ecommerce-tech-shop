package com.trinhminhvi.techshop.features.flashsale.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
public class FlashSaleCampaignResponse {
    private Integer campaignId;
    private String name;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Boolean allowCouponStacking;
    private Boolean isActive;
    private List<FlashSaleItemResponse> items;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FlashSaleItemResponse {
        private Integer itemId;
        private Integer variantId;
        private String sku;
        private BigDecimal originalPrice;
        private BigDecimal salePrice;
        private Integer quota;
        private Integer soldCount;
        private Integer remainingQuota;
    }
}
