package com.trinhminhvi.techshop.features.cart.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.cart.entity.Cart;
import com.trinhminhvi.techshop.features.user.entity.User;

@Repository
public interface CartRepository extends JpaRepository<Cart, Integer> {
    @Query("SELECT c.cartId FROM Cart c WHERE c.user = :user")
    Optional<Integer> findCartIdByUser(@Param("user") User user);


    @EntityGraph(attributePaths = {
            "cartItems",
            "cartItems.productVariant",
            "cartItems.productVariant.product",
            "cartItems.productVariant.product.productImages",
            "cartItems.productVariant.variantAttributes",
            "cartItems.productVariant.variantAttributes.attrValue",
            "cartItems.productVariant.variantAttributes.attrValue.attribute"
    })
    Optional<Cart> findByUser(User user);

}
