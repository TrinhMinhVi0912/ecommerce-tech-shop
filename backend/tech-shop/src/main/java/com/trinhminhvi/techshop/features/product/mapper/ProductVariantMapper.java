package com.trinhminhvi.techshop.features.product.mapper;

import org.mapstruct.Mapper;

import com.trinhminhvi.techshop.features.product.dto.response.ProductVariantResponse;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;

@Mapper(componentModel = "spring")
public interface ProductVariantMapper {
    ProductVariantResponse toProductVariantResponse(ProductVariant productVariant);
}