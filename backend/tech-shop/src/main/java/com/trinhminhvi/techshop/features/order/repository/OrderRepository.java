package com.trinhminhvi.techshop.features.order.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.order.entity.Order;
import com.trinhminhvi.techshop.features.order.dto.response.OrderSummaryForAdminResponse;
import com.trinhminhvi.techshop.features.order.enums.OrderStatus;
import com.trinhminhvi.techshop.features.user.entity.User;

@Repository
public interface OrderRepository extends JpaRepository<Order, String> {
        @Query(value = """
                SELECT new com.trinhminhvi.techshop.features.order.dto.response.OrderSummaryForAdminResponse(
                    o.orderId, o.receiverName, o.receiverPhone, o.finalPrice, o.status, o.createdAt)
                FROM Order o
                WHERE (:status IS NULL OR o.status = :status)
                  AND (:search IS NULL
                    OR LOWER(o.orderId) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(o.receiverName) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(o.receiverPhone) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(o.user.fullName) LIKE LOWER(CONCAT('%', :search, '%')))
                """, countQuery = """
                SELECT COUNT(o) FROM Order o
                WHERE (:status IS NULL OR o.status = :status)
                  AND (:search IS NULL
                    OR LOWER(o.orderId) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(o.receiverName) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(o.receiverPhone) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(o.user.fullName) LIKE LOWER(CONCAT('%', :search, '%')))
                """)
        Page<OrderSummaryForAdminResponse> findSummariesForAdmin(
                @Param("status") OrderStatus status, @Param("search") String search, Pageable pageable);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT o FROM Order o WHERE o.orderId = :orderId")
        Optional<Order> findByIdForUpdate(@Param("orderId") String orderId);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT o FROM Order o WHERE o.orderId = :orderId AND o.user = :user")
        Optional<Order> findByIdAndUserForUpdate(@Param("orderId") String orderId, @Param("user") User user);


        Page<Order> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

        Page<Order> findByUserAndStatusOrderByCreatedAtDesc(User user, OrderStatus status, Pageable pageable);

        @EntityGraph(attributePaths = {
                        "payment",
                        "coupon",
                        "orderItems",
                        "orderItems.productVariant",
                        "orderItems.productVariant.product",
                        "orderItems.productVariant.product.productImages"
        })
        List<Order> findByOrderIdIn(List<String> orderIds);

        // @Query("""
        // SELECT DISTINCT o
        // FROM Order o
        // LEFT JOIN FETCH o.payment
        // LEFT JOIN FETCH o.coupon
        // LEFT JOIN FETCH o.orderItems oi
        // LEFT JOIN FETCH oi.productVariant pv
        // LEFT JOIN FETCH pv.product p
        // LEFT JOIN FETCH p.productImages
        // LEFT JOIN FETCH pv.variantAttributes va
        // LEFT JOIN FETCH va.attrValue av
        // LEFT JOIN FETCH av.attribute
        // WHERE o.orderId = :orderId
        // AND o.user = :user
        // """)
        // Optional<Order> findOrderDetail(
        // @Param("orderId") String orderId,
        // @Param("user") User user);

        @Query("""
                        SELECT DISTINCT o
                        FROM Order o
                        LEFT JOIN FETCH o.payment
                        LEFT JOIN FETCH o.coupon
                        LEFT JOIN FETCH o.orderItems oi
                        LEFT JOIN FETCH oi.productVariant pv
                        LEFT JOIN FETCH pv.product p
                        LEFT JOIN FETCH p.brand
                        LEFT JOIN FETCH p.category
                        LEFT JOIN FETCH p.category.category
                        WHERE o.orderId=:orderId
                                                """)
        Optional<Order> findOrderDetailForAdmin(
                        @Param("orderId") String orderId);

        @Query("""
                        SELECT DISTINCT o
                        FROM Order o
                        LEFT JOIN FETCH o.payment
                        LEFT JOIN FETCH o.coupon
                        LEFT JOIN FETCH o.orderItems oi
                        LEFT JOIN FETCH oi.productVariant pv
                        LEFT JOIN FETCH pv.product p
                        LEFT JOIN FETCH p.brand
                        LEFT JOIN FETCH p.category
                        LEFT JOIN FETCH p.category.category
                        WHERE o.orderId=:orderId
                        AND o.user=:user
                                                """)
        Optional<Order> findOrderDetail(
                        @Param("orderId") String orderId,
                        @Param("user") User user);

        @Query("""
                        SELECT DISTINCT o
                        FROM Order o
                        LEFT JOIN FETCH o.payment
                        LEFT JOIN FETCH o.coupon
                        LEFT JOIN FETCH o.orderItems oi
                        LEFT JOIN FETCH oi.productVariant
                        WHERE o.orderId = :orderId
                        AND o.user = :user
                        """)
        Optional<Order> findByOrderIdAndUser(
                        @Param("orderId") String orderId,
                        @Param("user") User user);

        Page<Order> findByStatus(OrderStatus status, Pageable pageable);

        @Query("""
                        SELECT o
                        FROM Order o
                        WHERE
                                (:status IS NULL OR o.status = :status)
                        AND
                                (
                                        :search IS NULL
                                        OR LOWER(o.orderId) LIKE LOWER(CONCAT('%', :search, '%'))
                                        OR LOWER(o.receiverName) LIKE LOWER(CONCAT('%', :search, '%'))
                                        OR LOWER(o.receiverPhone) LIKE LOWER(CONCAT('%', :search, '%'))
                                        OR LOWER(o.user.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                                )
                        """)
        Page<Order> findAllForAdmin(
                        @Param("status") OrderStatus status,
                        @Param("search") String search,
                        Pageable pageable);

        long countByStatus(OrderStatus status);

        @Query("""
                        SELECT COALESCE(SUM(o.finalPrice),0)
                        FROM Order o
                        WHERE o.status = :status
                        """)

        BigDecimal getTotalRevenue(@Param("status") OrderStatus status);

        @Query(value = """
                        SELECT
                            MONTH(created_at) AS label,
                            SUM(final_price) AS revenue
                        FROM orders
                        WHERE status = 'COMPLETED'
                          AND YEAR(created_at) = :year
                        GROUP BY MONTH(created_at)
                        ORDER BY MONTH(created_at)
                        """, nativeQuery = true)
        List<Object[]> revenueByMonth(Integer year);

        @Query(value = """
                        SELECT
                            QUARTER(created_at) AS label,
                            SUM(final_price) AS revenue
                        FROM orders
                        WHERE status = 'COMPLETED'
                          AND YEAR(created_at) = :year
                        GROUP BY QUARTER(created_at)
                        ORDER BY QUARTER(created_at)
                        """, nativeQuery = true)
        List<Object[]> revenueByQuarter(Integer year);

        @Query(value = """
                        SELECT
                            YEAR(created_at) AS label,
                            SUM(final_price) AS revenue
                        FROM orders
                        WHERE status = 'COMPLETED'
                        GROUP BY YEAR(created_at)
                        ORDER BY YEAR(created_at)
                        """, nativeQuery = true)
        List<Object[]> revenueByYear();

        @Query(value = """
                        SELECT
                              MOD(YEARWEEK(created_at, 3), 100) AS label,
                            COUNT(*) AS total_orders
                        FROM orders
                        WHERE status = 'COMPLETED'
                            AND YEARWEEK(created_at, 3) DIV 100 = :year
                          GROUP BY MOD(YEARWEEK(created_at, 3), 100)
                          ORDER BY label
                        """, nativeQuery = true)
        List<Object[]> orderByWeek(@Param("year") Integer year);

        @Query(value = """
                        SELECT
                            MONTH(created_at) AS label,
                            COUNT(*) AS total_orders
                        FROM orders
                        WHERE status = 'COMPLETED'
                          AND YEAR(created_at) = :year
                        GROUP BY MONTH(created_at)
                        ORDER BY MONTH(created_at)
                        """, nativeQuery = true)
        List<Object[]> orderByMonth(@Param("year") Integer year);

        @Query(value = """
                        SELECT
                            QUARTER(created_at) AS label,
                            COUNT(*) AS total_orders
                        FROM orders
                        WHERE status = 'COMPLETED'
                          AND YEAR(created_at) = :year
                        GROUP BY QUARTER(created_at)
                        ORDER BY QUARTER(created_at)
                        """, nativeQuery = true)
        List<Object[]> orderByQuarter(@Param("year") Integer year);

        @Query(value = """
                        SELECT
                            YEAR(created_at) AS label,
                            COUNT(*) AS total_orders
                        FROM orders
                        WHERE status = 'COMPLETED'
                        GROUP BY YEAR(created_at)
                        ORDER BY YEAR(created_at)
                        """, nativeQuery = true)
        List<Object[]> orderByYear();

}
