package com.trinhminhvi.techshop.features.notification.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.notification.entity.EmailOutbox;
import com.trinhminhvi.techshop.features.notification.enums.EmailOutboxStatus;

@Repository
public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, Integer> {

    Optional<EmailOutbox> findByEventKey(String eventKey);

    boolean existsByEventKey(String eventKey);

    @Query("""
            SELECT e FROM EmailOutbox e
            WHERE e.status = :status
              AND e.retryCount < e.maxRetries
              AND (e.nextRetryAt IS NULL OR e.nextRetryAt <= :now)
            ORDER BY e.createdAt ASC, e.emailId ASC
            """)
    List<EmailOutbox> findReadyToSend(
            @Param("status") EmailOutboxStatus status,
            @Param("now") LocalDateTime now);
}
