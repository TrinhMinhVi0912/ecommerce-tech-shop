package com.trinhminhvi.techshop.features.product.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;

@Repository
public interface ProductVariantRepository extends JpaRepository<ProductVariant, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pv FROM ProductVariant pv WHERE pv.variantId IN :ids ORDER BY pv.variantId")
    List<ProductVariant> findAllByIdForUpdate(@Param("ids") List<Integer> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pv FROM ProductVariant pv WHERE pv.product = :product ORDER BY pv.variantId")
    List<ProductVariant> findAllByProductForUpdate(@Param("product") Product product);

    @Query("""
                SELECT DISTINCT pv
                FROM ProductVariant pv
                LEFT JOIN FETCH pv.variantAttributes va
                LEFT JOIN FETCH va.attrValue av
                LEFT JOIN FETCH av.attribute
                WHERE pv.product = :product AND pv.isActive = true
            """)
    List<ProductVariant> findAllByProductWithAttributes(Product product);

    @Query("""
                SELECT DISTINCT pv
                FROM ProductVariant pv
                LEFT JOIN FETCH pv.variantAttributes
                WHERE pv.product = :product AND pv.isActive = true
            """)
    List<ProductVariant> findAllByProductWithVariantAttributes(Product product);

    @Query("""
            SELECT DISTINCT pv
            FROM ProductVariant pv
            LEFT JOIN FETCH pv.variantAttributes va
            LEFT JOIN FETCH va.attrValue av
            LEFT JOIN FETCH av.attribute
            WHERE pv.variantId IN :ids
            """)
    List<ProductVariant> findAllByIdWithAttributes(@Param("ids") List<Integer> ids);

    @Query("""
            SELECT DISTINCT pv
            FROM ProductVariant pv
            LEFT JOIN FETCH pv.variantAttributes va
            LEFT JOIN FETCH va.attrValue av
            LEFT JOIN FETCH av.attribute
            WHERE pv.product.productId IN :productIds AND pv.isActive = true
            """)
    List<ProductVariant> findAllByProductIdsWithAttributes(@Param("productIds") List<Integer> productIds);
}
