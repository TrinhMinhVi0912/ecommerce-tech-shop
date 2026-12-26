package com.trinhminhvi.techshop.features.flashsale.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.flashsale.entity.FlashSaleCampaign;

@Repository
public interface FlashSaleCampaignRepository extends JpaRepository<FlashSaleCampaign, Integer> {

    @Query("""
            SELECT DISTINCT c FROM FlashSaleCampaign c
            LEFT JOIN FETCH c.items i
            LEFT JOIN FETCH i.variant
            WHERE c.isActive = true
              AND c.startTime <= :now
              AND c.endTime > :now
            ORDER BY c.endTime ASC
            """)
    List<FlashSaleCampaign> findActiveAt(@Param("now") LocalDateTime now);
}
