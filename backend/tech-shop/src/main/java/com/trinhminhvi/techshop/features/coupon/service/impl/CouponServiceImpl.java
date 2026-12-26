package com.trinhminhvi.techshop.features.coupon.service.impl;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.NotFoundException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.features.coupon.CouponCodes;
import com.trinhminhvi.techshop.features.coupon.dto.request.CreateCouponRequest;
import com.trinhminhvi.techshop.features.coupon.dto.request.GetCouponUsageRequest;
import com.trinhminhvi.techshop.features.coupon.dto.request.GetCouponsRequest;
import com.trinhminhvi.techshop.features.coupon.dto.request.UpdateCouponRequest;
import com.trinhminhvi.techshop.features.coupon.dto.request.UpdateCouponStatusRequest;
import com.trinhminhvi.techshop.features.coupon.dto.response.CouponDetailResponse;
import com.trinhminhvi.techshop.features.coupon.dto.response.CouponResponse;
import com.trinhminhvi.techshop.features.coupon.dto.response.CouponUsageResponse;
import com.trinhminhvi.techshop.features.coupon.dto.response.CreateCouponResponse;
import com.trinhminhvi.techshop.features.coupon.entity.Coupon;
import com.trinhminhvi.techshop.features.coupon.entity.CouponUsage;
import com.trinhminhvi.techshop.features.coupon.enums.DiscountType;
import com.trinhminhvi.techshop.features.coupon.mapper.CouponMapper;
import com.trinhminhvi.techshop.features.coupon.repository.CouponRepository;
import com.trinhminhvi.techshop.features.coupon.repository.CouponUsageRepository;
import com.trinhminhvi.techshop.features.coupon.service.CouponService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CouponServiceImpl implements CouponService {

    private final CouponRepository couponRepository;
    private final CouponUsageRepository couponUsageRepository;
    private final CouponMapper couponMapper;

    // Helper dành cho tạo coupon chủ yếu là validation

    private void validateCouponCode(
            Integer couponId,
            String code) {

        if (code == null || code.isBlank()) {
            throw new BadRequestException(ErrorCode.COUPON_CODE_CANNOT_BE_BLANK);
        }

        String normalizedCode = CouponCodes.normalize(code);

        boolean exists;

        if (couponId == null) {
            exists = couponRepository.existsByCode(normalizedCode);
        } else {
            exists = couponRepository.existsByCodeAndCouponIdNot(
                    normalizedCode,
                    couponId);
        }

        if (exists) {
            throw new ConflictException(ErrorCode.COUPON_CODE_ALREADY_EXISTS);
        }
    }

    private void validateDiscount(
            DiscountType discountType,
            BigDecimal discount,
            BigDecimal maximumDiscount) {

        if (discount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException(ErrorCode.DISCOUNT_MUST_BE_GREATER_THAN_ZERO);
        }

        if (discountType == DiscountType.PERCENT) {

            if (discount.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new BadRequestException(ErrorCode.PERCENTAGE_DISCOUNT_CANNOT_EXCEED_100);
            }

            if (maximumDiscount == null
                    || maximumDiscount.compareTo(BigDecimal.ZERO) <= 0) {

                throw new BadRequestException(ErrorCode.MAXIMUM_DISCOUNT_IS_REQUIRED_FOR_PERCENTAGE_COUPONS);
            }

        } else {

            if (maximumDiscount != null) {
                throw new BadRequestException(ErrorCode.MAXIMUM_DISCOUNT_MUST_BE_NULL_FOR_FIXED_DISCOUNT_COUPONS);
            }
        }
    }

    private void validateQuantity(Integer quantity) {

        if (quantity == null || quantity <= 0) {
            throw new BadRequestException(ErrorCode.COUPON_QUANTITY_MUST_BE_GREATER_THAN_ZERO);
        }
    }

    private void validateMinimumOrder(BigDecimal minimumOrder) {

        if (minimumOrder == null
                || minimumOrder.compareTo(BigDecimal.ZERO) < 0) {

            throw new BadRequestException(ErrorCode.MINIMUM_ORDER_CANNOT_BE_NEGATIVE);
        }
    }

    private void validateDate(
            LocalDateTime startDate,
            LocalDateTime expireDate) {

        if (startDate == null) {
            throw new BadRequestException(ErrorCode.START_DATE_IS_REQUIRED);
        }

        if (expireDate == null) {
            throw new BadRequestException(ErrorCode.EXPIRE_DATE_IS_REQUIRED);
        }

        if (!startDate.isBefore(expireDate)) {
            throw new BadRequestException(ErrorCode.EXPIRE_DATE_MUST_BE_AFTER_START_DATE);
        }
    }

    private void validateCreateCoupon(
            CreateCouponRequest request) {

        validateCouponCode(
                null,
                request.getCode());

        validateDiscount(
                request.getDiscountType(),
                request.getDiscount(),
                request.getMaximumDiscount());

        validateQuantity(request.getQuantity());

        validateMinimumOrder(request.getMinimumOrder());

        validateDate(
                request.getStartDate(),
                request.getExpireDate());
    }

    // Helper dành cho update coupon
    private void validateUpdateCoupon(
            Integer couponId,
            UpdateCouponRequest request) {

        validateCouponCode(
                couponId,
                request.getCode());

        validateDiscount(
                request.getDiscountType(),
                request.getDiscount(),
                request.getMaximumDiscount());

        validateQuantity(request.getQuantity());

        validateMinimumOrder(request.getMinimumOrder());

        validateDate(
                request.getStartDate(),
                request.getExpireDate());
    }

    @Override
    @Transactional
    public CreateCouponResponse createCoupon(CreateCouponRequest request) {

        validateCreateCoupon(request);

        Coupon coupon = couponMapper.toCoupon(request);

        coupon.setName(request.getName().trim());

        coupon.setCode(CouponCodes.normalize(request.getCode()));

        coupon.setDescription(
                request.getDescription() == null
                        ? null
                        : request.getDescription().trim());

        if (coupon.getActive() == null) {
            coupon.setActive(true);
        }

        coupon.setCreatedAt(LocalDateTime.now());

        coupon.setUpdatedAt(LocalDateTime.now());

        Coupon savedCoupon = couponRepository.save(coupon);

        return couponMapper.toCreateCouponResponse(savedCoupon);
    }

    @Override
    @Transactional
    public CouponDetailResponse updateCoupon(
            Integer couponId,
            UpdateCouponRequest request) {

        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.COUPON_NOT_FOUND));

        validateUpdateCoupon(couponId, request);

        couponMapper.updateCouponFromRequest(request, coupon);

        coupon.setName(request.getName().trim());

        coupon.setCode(CouponCodes.normalize(request.getCode()));

        coupon.setDescription(
                request.getDescription() == null
                        ? null
                        : request.getDescription().trim());

        coupon.setUpdatedAt(LocalDateTime.now());

        Coupon savedCoupon = couponRepository.save(coupon);

        return couponMapper.toCouponDetailResponse(savedCoupon);
    }

    @Override
    @Transactional(readOnly = true)
    public CouponDetailResponse getCouponById(Integer couponId) {

        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.COUPON_NOT_FOUND));

        return couponMapper.toCouponDetailResponse(coupon);
    }

    @Override
    @Transactional(readOnly = true)
    public PageableResponse<List<CouponResponse>> getAllCoupons(
            Pageable pageable,
            GetCouponsRequest request) {

        Page<Coupon> pageCoupons = couponRepository.searchCoupons(
                request.getSearch(),
                request.getActive(),
                pageable);

        List<Integer> couponIds = pageCoupons.getContent().stream()
                .map(Coupon::getCouponId)
                .toList();
        Map<Integer, Long> usageCounts = couponIds.isEmpty() ? Map.of()
                : couponUsageRepository.countUsageByCouponIds(couponIds).stream()
                        .collect(Collectors.toMap(
                                CouponUsageRepository.UsageCount::getCouponId,
                                CouponUsageRepository.UsageCount::getTotalUsage));

        List<CouponResponse> responses = pageCoupons.getContent()
                .stream()
                .map(coupon -> {

                    CouponResponse response = couponMapper.toCouponResponse(coupon);

                    response.setTotalUsage(usageCounts.getOrDefault(coupon.getCouponId(), 0L));

                    return response;
                })
                .toList();

        return PageableResponse.<List<CouponResponse>>builder()
                .pageNum(request.getPageNum())
                .pageSize(request.getPageSize())
                .totalElements(pageCoupons.getTotalElements())
                .totalPages(pageCoupons.getTotalPages())
                .items(responses)
                .build();
    }

    @Override
    @Transactional
    public CouponDetailResponse updateCouponStatus(
            Integer couponId,
            UpdateCouponStatusRequest request) {

        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.COUPON_NOT_FOUND));

        coupon.setActive(request.getActive());

        coupon.setUpdatedAt(LocalDateTime.now());

        Coupon savedCoupon = couponRepository.save(coupon);

        return couponMapper.toCouponDetailResponse(savedCoupon);
    }

    @Override
    @Transactional(readOnly = true)
    public PageableResponse<List<CouponUsageResponse>> getCouponUsages(
            Integer couponId,
            Pageable pageable,
            GetCouponUsageRequest request) {

        if (!couponRepository.existsById(couponId)) {
            throw new NotFoundException(ErrorCode.COUPON_NOT_FOUND);
        }

        Page<CouponUsage> pageCouponUsage = couponUsageRepository.findCouponUsages(
                couponId,
                request.getSearch(),
                pageable);

        List<CouponUsageResponse> responses = pageCouponUsage.getContent()
                .stream()
                .map(usage -> CouponUsageResponse.builder()
                        .usageId(usage.getUsageId())
                        .userId(usage.getUser().getUserId())
                        .username(usage.getUser().getUserName()) // sửa ở đây
                        .email(usage.getUser().getEmail())
                        .usedAt(usage.getUsedAt())
                        .build())
                .toList();

        return PageableResponse.<List<CouponUsageResponse>>builder()
                .pageNum(request.getPageNum())
                .pageSize(request.getPageSize())
                .totalElements(pageCouponUsage.getTotalElements())
                .totalPages(pageCouponUsage.getTotalPages())
                .items(responses)
                .build();
    }

}
