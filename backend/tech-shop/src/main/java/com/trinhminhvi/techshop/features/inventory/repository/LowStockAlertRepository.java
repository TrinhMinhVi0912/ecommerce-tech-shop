package com.trinhminhvi.techshop.features.inventory.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.inventory.entity.LowStockAlert;
import com.trinhminhvi.techshop.features.inventory.enums.LowStockAlertStatus;

@Repository
public interface LowStockAlertRepository extends JpaRepository<LowStockAlert, Integer> {
    Optional<LowStockAlert> findFirstByVariantVariantIdAndStatus(Integer variantId, LowStockAlertStatus status);

    List<LowStockAlert> findAllByStatusOrderByTriggeredAtDescAlertIdDesc(LowStockAlertStatus status);
}
