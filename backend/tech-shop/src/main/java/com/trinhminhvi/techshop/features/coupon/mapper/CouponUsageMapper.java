package com.trinhminhvi.techshop.features.coupon.mapper;

import org.mapstruct.Mapper;

import com.trinhminhvi.techshop.features.coupon.dto.response.CouponUsageResponse;
import com.trinhminhvi.techshop.features.coupon.entity.CouponUsage;

@Mapper(componentModel = "spring")
public interface CouponUsageMapper {

    CouponUsageResponse toCouponUsageResponse(CouponUsage couponUsage);

}
