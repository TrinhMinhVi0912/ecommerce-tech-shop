package com.trinhminhvi.techshop.features.flashsale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.features.flashsale.dto.request.CreateFlashSaleRequest;
import com.trinhminhvi.techshop.features.flashsale.dto.request.FlashSaleItemRequest;
import com.trinhminhvi.techshop.features.flashsale.entity.FlashSaleCampaign;
import com.trinhminhvi.techshop.features.flashsale.entity.FlashSaleItem;
import com.trinhminhvi.techshop.features.flashsale.repository.FlashSaleCampaignRepository;
import com.trinhminhvi.techshop.features.flashsale.repository.FlashSaleItemRepository;
import com.trinhminhvi.techshop.features.flashsale.service.impl.FlashSaleServiceImpl;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;

@ExtendWith(MockitoExtension.class)
class FlashSaleServiceTest {

    @Mock
    private FlashSaleCampaignRepository campaignRepository;

    @Mock
    private FlashSaleItemRepository itemRepository;

    @Mock
    private ProductVariantRepository variantRepository;

    @InjectMocks
    private FlashSaleServiceImpl service;

    @Test
    void campaignWindowIsHalfOpenStartInclusiveEndExclusive() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 26, 20, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 26, 22, 0);
        FlashSaleCampaign campaign = FlashSaleCampaign.builder()
                .startTime(start)
                .endTime(end)
                .isActive(true)
                .build();

        assertFalse(campaign.isRunningAt(start.minusSeconds(1)));
        assertTrue(campaign.isRunningAt(start));
        assertTrue(campaign.isRunningAt(end.minusSeconds(1)));
        assertFalse(campaign.isRunningAt(end));
    }

    @Test
    void createCampaignRejectsInvalidWindowQuotaAndOverlap() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 27, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 27, 12, 0);

        BadRequestException windowEx = assertThrows(BadRequestException.class, () -> service.createCampaign(
                CreateFlashSaleRequest.builder()
                        .name("Bad Window")
                        .startTime(end)
                        .endTime(start)
                        .items(List.of())
                        .build()
        ));
        assertEquals(ErrorCode.FLASH_SALE_INVALID_WINDOW, windowEx.getErrorCode());

        ProductVariant variant = ProductVariant.builder()
                .variantId(5)
                .sku("SKU-FS-5")
                .price(BigDecimal.valueOf(20_000_000))
                .stock(3)
                .build();
        when(variantRepository.findById(5)).thenReturn(Optional.of(variant));

        BadRequestException quotaEx = assertThrows(BadRequestException.class, () -> service.createCampaign(
                CreateFlashSaleRequest.builder()
                        .name("Over Quota")
                        .startTime(start)
                        .endTime(end)
                        .items(List.of(FlashSaleItemRequest.builder()
                                .variantId(5)
                                .salePrice(BigDecimal.valueOf(15_000_000))
                                .quota(10)
                                .build()))
                        .build()
        ));
        assertEquals(ErrorCode.FLASH_SALE_INVALID_ITEM, quotaEx.getErrorCode());

        when(itemRepository.existsOverlappingActiveCampaign(5, start, end)).thenReturn(true);
        ConflictException overlapEx = assertThrows(ConflictException.class, () -> service.createCampaign(
                CreateFlashSaleRequest.builder()
                        .name("Overlap")
                        .startTime(start)
                        .endTime(end)
                        .items(List.of(FlashSaleItemRequest.builder()
                                .variantId(5)
                                .salePrice(BigDecimal.valueOf(15_000_000))
                                .quota(2)
                                .build()))
                        .build()
        ));
        assertEquals(ErrorCode.FLASH_SALE_OVERLAP, overlapEx.getErrorCode());
    }

    @Test
    void reserveQuotaEnforcesCouponRuleAndQuotaLimit() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 26, 21, 0);
        FlashSaleCampaign campaign = FlashSaleCampaign.builder()
                .campaignId(1)
                .startTime(now.minusHours(1))
                .endTime(now.plusHours(1))
                .allowCouponStacking(false)
                .isActive(true)
                .build();
        FlashSaleItem item = FlashSaleItem.builder()
                .itemId(10)
                .campaign(campaign)
                .salePrice(BigDecimal.valueOf(15_000_000))
                .quota(2)
                .soldCount(1)
                .build();

        when(itemRepository.findActiveByVariantIdForUpdate(5, now)).thenReturn(Optional.of(item));

        BadRequestException couponEx = assertThrows(
                BadRequestException.class,
                () -> service.reserveQuota(5, 1, true, now)
        );
        assertEquals(ErrorCode.FLASH_SALE_COUPON_NOT_ALLOWED, couponEx.getErrorCode());

        ConflictException quotaEx = assertThrows(
                ConflictException.class,
                () -> service.reserveQuota(5, 2, false, now)
        );
        assertEquals(ErrorCode.FLASH_SALE_QUOTA_EXCEEDED, quotaEx.getErrorCode());

        var reserved = service.reserveQuota(5, 1, false, now);
        assertNotNull(reserved);
        assertEquals(BigDecimal.valueOf(15_000_000), reserved.salePrice());
        assertEquals(2, item.getSoldCount());
        verify(itemRepository).save(item);
    }

    @Test
    void releaseQuotaNeverGoesBelowZero() {
        FlashSaleItem item = FlashSaleItem.builder()
                .soldCount(1)
                .quota(5)
                .build();
        when(itemRepository.findByCampaignIdAndVariantIdForUpdate(1, 5)).thenReturn(Optional.of(item));

        service.releaseQuota(1, 5, 3);

        assertEquals(0, item.getSoldCount());
        verify(itemRepository).save(item);
    }
}
