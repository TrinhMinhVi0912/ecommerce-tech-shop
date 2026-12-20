package com.trinhminhvi.techshop.features.order.mapper;

import org.mapstruct.Mapper;

import com.trinhminhvi.techshop.features.order.dto.response.OrderSummaryForAdminResponse;
import com.trinhminhvi.techshop.features.order.entity.Order;

@Mapper(componentModel = "spring")
public interface OrderMapper {
    OrderSummaryForAdminResponse toOrderSummaryForAdminResponse(Order order);
}
