package com.trinhminhvi.techshop.features.flashsale.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.trinhminhvi.techshop.features.flashsale.dto.request.CreateFlashSaleRequest;
import com.trinhminhvi.techshop.features.flashsale.dto.response.FlashSaleCampaignResponse;

public interface FlashSaleService {

    record ReservedFlashSalePrice(
            Integer campaignId,
            BigDecimal salePrice,
            boolean allowCouponStacking
    ) {
    }

    FlashSaleCampaignResponse createCampaign(CreateFlashSaleRequest request);

    List<FlashSaleCampaignResponse> getActiveCampaigns(LocalDateTime now);

    ReservedFlashSalePrice reserveQuota(Integer variantId, int quantity, boolean couponApplied, LocalDateTime now);

    void releaseQuota(Integer campaignId, Integer variantId, int quantity);
}
