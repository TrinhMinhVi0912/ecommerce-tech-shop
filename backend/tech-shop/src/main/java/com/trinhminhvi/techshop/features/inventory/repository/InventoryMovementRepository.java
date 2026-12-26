package com.trinhminhvi.techshop.features.inventory.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.inventory.entity.InventoryMovement;

@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Integer> {
    List<InventoryMovement> findAllByVariantVariantIdOrderByCreatedAtDescMovementIdDesc(Integer variantId);
}
