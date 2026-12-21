package com.trinhminhvi.techshop.features.order.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.order.entity.OrderItem;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Integer> {

    @Query(value = """
            WITH allocated_items AS (
                SELECT oi.*, o.total_price, o.final_price,
                    CAST(oi.price * oi.quantity AS DECIMAL(30, 12)) AS gross,
                    SUM(oi.price * oi.quantity) OVER (
                        PARTITION BY oi.order_id ORDER BY oi.order_item_id
                        ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW
                    ) AS cumulative_gross
                FROM order_items oi
                JOIN orders o ON oi.order_id = o.order_id
                WHERE o.status = 'COMPLETED'
                  AND o.created_at >= :startDate AND o.created_at < :endDate
            )
            SELECT
                p.product_id,
                p.name,
                pi.image_path,
                b.name,
                c.name,
                SUM(oi.quantity) AS total_sold,
                SUM(CASE WHEN oi.total_price = 0 THEN 0 ELSE
                    ROUND(oi.cumulative_gross * oi.final_price / oi.total_price, 0)
                    - ROUND((oi.cumulative_gross - oi.gross) * oi.final_price / oi.total_price, 0)
                    END) AS revenue
            FROM allocated_items oi

            JOIN product_variants pv
                ON oi.variant_id = pv.variant_id

            JOIN products p
                ON pv.product_id = p.product_id

            JOIN brand b
                ON p.brand_id = b.brand_id

            JOIN categories c
                ON p.category_id = c.category_id

            LEFT JOIN (SELECT product_id, MIN(image_path) AS image_path
                       FROM product_img WHERE is_thumbnail = true GROUP BY product_id) pi
                ON pi.product_id = p.product_id

            GROUP BY
                p.product_id,
                p.name,
                pi.image_path,
                b.name,
                c.name

            ORDER BY
                total_sold DESC,
                revenue DESC

            LIMIT 10
            """, nativeQuery = true)
    List<Object[]> findTopSellingProducts(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

}
