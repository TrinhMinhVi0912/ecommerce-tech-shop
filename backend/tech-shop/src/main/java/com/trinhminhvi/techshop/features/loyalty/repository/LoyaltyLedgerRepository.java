package com.trinhminhvi.techshop.features.loyalty.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.loyalty.entity.LoyaltyLedgerEntry;

@Repository
public interface LoyaltyLedgerRepository extends JpaRepository<LoyaltyLedgerEntry, Integer> {

    Optional<LoyaltyLedgerEntry> findByEventKey(String eventKey);

    @Query("SELECT COALESCE(SUM(e.pointsDelta), 0) FROM LoyaltyLedgerEntry e WHERE e.user.userId = :userId")
    int sumPointsByUserId(@Param("userId") String userId);

    List<LoyaltyLedgerEntry> findAllByUserUserIdOrderByCreatedAtDescEntryIdDesc(String userId);
}
