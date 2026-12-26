package com.trinhminhvi.techshop.features.product.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductSpec;

@Repository
public interface ProductSpecRepository extends JpaRepository<ProductSpec, Integer> {

    List<ProductSpec> findAllByProductOrderBySpecKeyAscSpecValueAsc(Product product);

    @Query("SELECT ps FROM ProductSpec ps WHERE ps.product.productId IN :productIds ORDER BY ps.specKey ASC, ps.specValue ASC")
    List<ProductSpec> findAllByProductIds(@Param("productIds") Collection<Integer> productIds);

    @Modifying
    @Query("DELETE FROM ProductSpec ps WHERE ps.product = :product")
    void deleteAllByProduct(@Param("product") Product product);
}
