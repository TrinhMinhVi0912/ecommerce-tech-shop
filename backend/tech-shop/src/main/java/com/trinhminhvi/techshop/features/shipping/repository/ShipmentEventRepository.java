package com.trinhminhvi.techshop.features.shipping.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.shipping.entity.ShipmentEvent;

@Repository
public interface ShipmentEventRepository extends JpaRepository<ShipmentEvent, Integer> {
    List<ShipmentEvent> findAllByShipmentShipmentIdOrderByOccurredAtAscEventIdAsc(Integer shipmentId);

    boolean existsByExternalEventId(String externalEventId);
}
