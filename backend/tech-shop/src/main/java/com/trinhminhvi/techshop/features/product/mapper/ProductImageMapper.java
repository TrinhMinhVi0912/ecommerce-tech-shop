package com.trinhminhvi.techshop.features.product.mapper;

import org.mapstruct.Mapper;

import com.trinhminhvi.techshop.features.product.dto.response.ProductImageResponse;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;

@Mapper(componentModel = "spring")
public interface ProductImageMapper {
    ProductImageResponse toProductImageResponse(ProductImage productImage);
}