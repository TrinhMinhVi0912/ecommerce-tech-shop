package com.trinhminhvi.techshop.features.product.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.product.entity.Attribute;
import com.trinhminhvi.techshop.features.product.entity.AttributeValue;

@Repository
public interface AttributeValueRepository extends JpaRepository<AttributeValue, Integer> {
    Optional<AttributeValue> findByAttributeAndValueIgnoreCase(Attribute attribute, String value);
}
