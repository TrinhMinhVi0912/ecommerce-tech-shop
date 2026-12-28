package com.trinhminhvi.techshop.features.product.repository;

import java.math.BigDecimal;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.product.entity.Product;

@Repository
public interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {
        @Query(value = """
                        SELECT DISTINCT p
                        FROM Product p
                        WHERE
                            (:isActive IS NULL OR p.isActive = :isActive)
                            AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')))
                            AND (:brandId IS NULL OR p.brand.brandId = :brandId)
                            AND (
                                :categoryIds IS NULL
                                OR p.category.categoryId IN :categoryIds
                            )
                            AND (:minPrice IS NULL OR p.basePrice >= :minPrice)
                            AND (:maxPrice IS NULL OR p.basePrice <= :maxPrice)
                        """,
                countQuery = """
                        SELECT COUNT(DISTINCT p)
                        FROM Product p
                        WHERE
                            (:isActive IS NULL OR p.isActive = :isActive)
                            AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')))
                            AND (:brandId IS NULL OR p.brand.brandId = :brandId)
                            AND (
                                :categoryIds IS NULL
                                OR p.category.categoryId IN :categoryIds
                            )
                            AND (:minPrice IS NULL OR p.basePrice >= :minPrice)
                            AND (:maxPrice IS NULL OR p.basePrice <= :maxPrice)
                        """)
        Page<Product> searchProduct(
                        @Param("search") String search,
                        @Param("minPrice") BigDecimal minPrice,
                        @Param("maxPrice") BigDecimal maxPrice,
                        @Param("brandId") Integer brandId,
                        @Param("categoryIds") Set<Integer> categoryIds,
                        @Param("isActive") Boolean isActive,
                        Pageable pageable);

        @Query(value = """
                        SELECT DISTINCT p
                        FROM Product p
                        WHERE
                            (:isActive IS NULL OR p.isActive = :isActive)
                            AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')))
                            AND (:brandId IS NULL OR p.brand.brandId = :brandId)
                            AND (:categoryId IS NULL OR p.category.categoryId = :categoryId)
                            AND (:minPrice IS NULL OR p.basePrice >= :minPrice)
                            AND (:maxPrice IS NULL OR p.basePrice <= :maxPrice)
                        """,
                countQuery = """
                        SELECT COUNT(DISTINCT p)
                        FROM Product p
                        WHERE
                            (:isActive IS NULL OR p.isActive = :isActive)
                            AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')))
                            AND (:brandId IS NULL OR p.brand.brandId = :brandId)
                            AND (:categoryId IS NULL OR p.category.categoryId = :categoryId)
                            AND (:minPrice IS NULL OR p.basePrice >= :minPrice)
                            AND (:maxPrice IS NULL OR p.basePrice <= :maxPrice)
                        """)
        Page<Product> searchProduct(
                        @Param("search") String search,
                        @Param("minPrice") BigDecimal minPrice,
                        @Param("maxPrice") BigDecimal maxPrice,
                        @Param("brandId") Integer brandId,
                        @Param("categoryId") Integer categoryId,
                        @Param("isActive") Boolean isActive,
                        Pageable pageable);

        boolean existsByCategoryCategoryId(Integer categoryId);

        boolean existsByBrandBrandId(Integer brandId);

        @Query("SELECT COUNT(p) > 0 FROM Product p WHERE LOWER(TRIM(p.name)) = LOWER(TRIM(:name))")
        boolean existsByNameIgnoreCaseTrim(@Param("name") String name);

        @Query("""
                        SELECT COUNT(p) > 0
                        FROM Product p
                        WHERE LOWER(TRIM(p.name)) = LOWER(TRIM(:name))
                        AND p.productId <> :productId
                        """)
        boolean existsByNameIgnoreCaseAndProductIdNot(
                        String name,
                        Integer productId);

        long countByIsActiveTrue();

        @Query("""
                        SELECT p.productId AS productId, p.name AS name, p.basePrice AS basePrice
                        FROM Product p
                        WHERE p.isActive = true
                        ORDER BY p.productId DESC
                        """)
        java.util.List<ProductSearchRow> findActiveForSearch();

        @Query("""
                        SELECT p FROM Product p
                        WHERE p.isActive = true
                          AND EXISTS (
                              SELECT 1 FROM ProductVariant pv
                              WHERE pv.product = p
                                AND pv.isActive = true
                                AND pv.stock > 0
                          )
                        ORDER BY p.productId DESC
                        """)
        java.util.List<Product> findActiveInStockProducts();

        interface ProductSearchRow {
                Integer getProductId();

                String getName();

                BigDecimal getBasePrice();
        }
}
