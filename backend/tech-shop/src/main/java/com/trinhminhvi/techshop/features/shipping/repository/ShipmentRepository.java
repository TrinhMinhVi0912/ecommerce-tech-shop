package com.trinhminhvi.techshop.features.shipping.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.shipping.entity.Shipment;

@Repository
public interface ShipmentRepository extends JpaRepository<Shipment, Integer> {
    Optional<Shipment> findByOrderOrderId(String orderId);

    Optional<Shipment> findByTrackingCodeIgnoreCase(String trackingCode);

    boolean existsByOrderOrderId(String orderId);

    boolean existsByTrackingCodeIgnoreCase(String trackingCode);
}
