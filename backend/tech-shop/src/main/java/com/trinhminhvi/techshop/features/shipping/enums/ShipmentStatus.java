package com.trinhminhvi.techshop.features.shipping.enums;

import java.util.Map;
import java.util.Set;

public enum ShipmentStatus {
    CREATED,
    READY_TO_PICK,
    IN_TRANSIT,
    DELIVERED,
    FAILED,
    CANCELLED;

    private static final Map<ShipmentStatus, Set<ShipmentStatus>> ALLOWED_TRANSITIONS = Map.of(
            CREATED, Set.of(READY_TO_PICK, IN_TRANSIT, CANCELLED),
            READY_TO_PICK, Set.of(IN_TRANSIT, FAILED, CANCELLED),
            IN_TRANSIT, Set.of(DELIVERED, FAILED),
            FAILED, Set.of(IN_TRANSIT, CANCELLED),
            DELIVERED, Set.of(),
            CANCELLED, Set.of()
    );

    public boolean canTransitionTo(ShipmentStatus next) {
        if (next == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(this, Set.of()).contains(next);
    }
}
