package com.trinhminhvi.techshop.features.coupon.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.coupon.entity.Coupon;

@Repository
public interface CouponRepository extends JpaRepository<Coupon, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Coupon c WHERE c.code = :code")
    Optional<Coupon> findByCodeForUpdate(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Coupon c WHERE c.couponId = :id")
    Optional<Coupon> findByIdForUpdate(@Param("id") Integer id);


    Optional<Coupon> findByCode(String code);

    boolean existsByCode(String code);

    boolean existsByCodeAndCouponIdNot(String code, Integer couponId);

    @Query("""
            SELECT c
            FROM Coupon c
            WHERE

                (
                    :search IS NULL
                    OR LOWER(c.name)
                        LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(c.code)
                        LIKE LOWER(CONCAT('%', :search, '%'))
                )

            AND

                (
                    :active IS NULL
                    OR c.active = :active
                )
            """)
    Page<Coupon> searchCoupons(
            String search,
            Boolean active,
            Pageable pageable);

}
