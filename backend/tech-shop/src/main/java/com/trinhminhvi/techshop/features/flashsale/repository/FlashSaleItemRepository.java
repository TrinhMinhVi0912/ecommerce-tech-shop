package com.trinhminhvi.techshop.features.flashsale.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.flashsale.entity.FlashSaleItem;

import jakarta.persistence.LockModeType;

@Repository
public interface FlashSaleItemRepository extends JpaRepository<FlashSaleItem, Integer> {

    @Query("""
            SELECT COUNT(i) > 0 FROM FlashSaleItem i
            JOIN i.campaign c
            WHERE i.variant.variantId = :variantId
              AND c.isActive = true
              AND c.startTime < :endTime
              AND c.endTime > :startTime
            """)
    boolean existsOverlappingActiveCampaign(
            @Param("variantId") Integer variantId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i FROM FlashSaleItem i
            JOIN FETCH i.campaign c
            WHERE i.variant.variantId = :variantId
              AND c.isActive = true
              AND c.startTime <= :now
              AND c.endTime > :now
            """)
    Optional<FlashSaleItem> findActiveByVariantIdForUpdate(
            @Param("variantId") Integer variantId,
            @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i FROM FlashSaleItem i
            WHERE i.campaign.campaignId = :campaignId
              AND i.variant.variantId = :variantId
            """)
    Optional<FlashSaleItem> findByCampaignIdAndVariantIdForUpdate(
            @Param("campaignId") Integer campaignId,
            @Param("variantId") Integer variantId);
}
