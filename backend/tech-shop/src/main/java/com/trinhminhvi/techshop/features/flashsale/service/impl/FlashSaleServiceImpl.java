package com.trinhminhvi.techshop.features.flashsale.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.features.flashsale.dto.request.CreateFlashSaleRequest;
import com.trinhminhvi.techshop.features.flashsale.dto.request.FlashSaleItemRequest;
import com.trinhminhvi.techshop.features.flashsale.dto.response.FlashSaleCampaignResponse;
import com.trinhminhvi.techshop.features.flashsale.entity.FlashSaleCampaign;
import com.trinhminhvi.techshop.features.flashsale.entity.FlashSaleItem;
import com.trinhminhvi.techshop.features.flashsale.repository.FlashSaleCampaignRepository;
import com.trinhminhvi.techshop.features.flashsale.repository.FlashSaleItemRepository;
import com.trinhminhvi.techshop.features.flashsale.service.FlashSaleService;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.util.Money;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FlashSaleServiceImpl implements FlashSaleService {

    private final FlashSaleCampaignRepository campaignRepository;
    private final FlashSaleItemRepository itemRepository;
    private final ProductVariantRepository variantRepository;

    @Override
    @Transactional
    public FlashSaleCampaignResponse createCampaign(CreateFlashSaleRequest request) {
        if (!request.getEndTime().isAfter(request.getStartTime())) {
            throw new BadRequestException(ErrorCode.FLASH_SALE_INVALID_WINDOW);
        }

        LocalDateTime now = LocalDateTime.now();
        FlashSaleCampaign campaign = FlashSaleCampaign.builder()
                .name(request.getName().trim())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .allowCouponStacking(Boolean.TRUE.equals(request.getAllowCouponStacking()))
                .isActive(true)
                .createdAt(now)
                .updatedAt(now)
                .items(new ArrayList<>())
                .build();

        Set<Integer> seenVariantIds = new HashSet<>();
        for (FlashSaleItemRequest itemReq : request.getItems()) {
            if (!seenVariantIds.add(itemReq.getVariantId())) {
                throw new BadRequestException(ErrorCode.FLASH_SALE_INVALID_ITEM,
                        "Duplicate variant in campaign: " + itemReq.getVariantId());
            }

            ProductVariant variant = variantRepository.findById(itemReq.getVariantId())
                    .orElseThrow(() -> new NotFoundException(ErrorCode.VARIANT_NOT_FOUND));

            BigDecimal salePrice = Money.vnd(itemReq.getSalePrice());
            if (salePrice.signum() <= 0 || (variant.getPrice() != null && salePrice.compareTo(variant.getPrice()) >= 0)) {
                throw new BadRequestException(ErrorCode.FLASH_SALE_INVALID_ITEM,
                        "Flash sale price must be > 0 and lower than regular price for SKU " + variant.getSku());
            }

            int stock = variant.getStock() != null ? variant.getStock() : 0;
            if (itemReq.getQuota() == null || itemReq.getQuota() <= 0 || itemReq.getQuota() > stock) {
                throw new BadRequestException(ErrorCode.FLASH_SALE_INVALID_ITEM,
                        "Quota must be between 1 and current stock (" + stock + ") for SKU " + variant.getSku());
            }

            if (itemRepository.existsOverlappingActiveCampaign(
                    variant.getVariantId(), request.getStartTime(), request.getEndTime())) {
                throw new ConflictException(ErrorCode.FLASH_SALE_OVERLAP,
                        "Overlapping active flash sale exists for SKU " + variant.getSku());
            }

            campaign.getItems().add(FlashSaleItem.builder()
                    .campaign(campaign)
                    .variant(variant)
                    .salePrice(salePrice)
                    .quota(itemReq.getQuota())
                    .soldCount(0)
                    .build());
        }

        return toResponse(campaignRepository.save(campaign));
    }

    @Override
    @Transactional(readOnly = true)
    public List<FlashSaleCampaignResponse> getActiveCampaigns(LocalDateTime now) {
        LocalDateTime effectiveNow = now != null ? now : LocalDateTime.now();
        return campaignRepository.findActiveAt(effectiveNow).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ReservedFlashSalePrice reserveQuota(Integer variantId, int quantity, boolean couponApplied, LocalDateTime now) {
        if (quantity <= 0) {
            throw new BadRequestException(ErrorCode.QUANTITY_MUST_BE_GREATER_THAN_0);
        }
        LocalDateTime effectiveNow = now != null ? now : LocalDateTime.now();
        Optional<FlashSaleItem> activeOpt = itemRepository.findActiveByVariantIdForUpdate(variantId, effectiveNow);
        if (activeOpt.isEmpty()) {
            return null;
        }

        FlashSaleItem item = activeOpt.get();
        FlashSaleCampaign campaign = item.getCampaign();
        if (!campaign.isRunningAt(effectiveNow)) {
            return null;
        }

        boolean allowCoupon = Boolean.TRUE.equals(campaign.getAllowCouponStacking());
        if (couponApplied && !allowCoupon) {
            throw new BadRequestException(ErrorCode.FLASH_SALE_COUPON_NOT_ALLOWED);
        }

        if (item.getRemainingQuota() < quantity) {
            throw new ConflictException(ErrorCode.FLASH_SALE_QUOTA_EXCEEDED);
        }

        item.setSoldCount((item.getSoldCount() != null ? item.getSoldCount() : 0) + quantity);
        itemRepository.save(item);

        return new ReservedFlashSalePrice(campaign.getCampaignId(), item.getSalePrice(), allowCoupon);
    }

    @Override
    @Transactional
    public void releaseQuota(Integer campaignId, Integer variantId, int quantity) {
        if (campaignId == null || variantId == null || quantity <= 0) {
            return;
        }
        itemRepository.findByCampaignIdAndVariantIdForUpdate(campaignId, variantId).ifPresent(item -> {
            int sold = item.getSoldCount() != null ? item.getSoldCount() : 0;
            item.setSoldCount(Math.max(0, sold - quantity));
            itemRepository.save(item);
        });
    }

    private FlashSaleCampaignResponse toResponse(FlashSaleCampaign campaign) {
        List<FlashSaleCampaignResponse.FlashSaleItemResponse> itemResponses = campaign.getItems().stream()
                .map(i -> FlashSaleCampaignResponse.FlashSaleItemResponse.builder()
                        .itemId(i.getItemId())
                        .variantId(i.getVariant().getVariantId())
                        .sku(i.getVariant().getSku())
                        .originalPrice(i.getVariant().getPrice())
                        .salePrice(i.getSalePrice())
                        .quota(i.getQuota())
                        .soldCount(i.getSoldCount())
                        .remainingQuota(i.getRemainingQuota())
                        .build())
                .toList();

        return FlashSaleCampaignResponse.builder()
                .campaignId(campaign.getCampaignId())
                .name(campaign.getName())
                .startTime(campaign.getStartTime())
                .endTime(campaign.getEndTime())
                .allowCouponStacking(campaign.getAllowCouponStacking())
                .isActive(campaign.getIsActive())
                .items(itemResponses)
                .build();
    }
}
