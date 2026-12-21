package com.trinhminhvi.techshop.features.coupon.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.trinhminhvi.techshop.features.coupon.dto.request.GetCouponsRequest;
import com.trinhminhvi.techshop.features.coupon.dto.response.CouponResponse;
import com.trinhminhvi.techshop.features.coupon.entity.Coupon;
import com.trinhminhvi.techshop.features.coupon.mapper.CouponMapper;
import com.trinhminhvi.techshop.features.coupon.repository.CouponRepository;
import com.trinhminhvi.techshop.features.coupon.repository.CouponUsageRepository;
import com.trinhminhvi.techshop.features.coupon.service.impl.CouponServiceImpl;

class CouponUsageBatchTest {
    private final CouponRepository coupons = mock(CouponRepository.class);
    private final CouponUsageRepository usages = mock(CouponUsageRepository.class);
    private final CouponMapper mapper = mock(CouponMapper.class);
    private final CouponServiceImpl service = new CouponServiceImpl(coupons, usages, mapper);

    @Test
    void countsAllCouponsInOneQueryAndDefaultsMissingCountsToZero() {
        var pageable = PageRequest.of(0, 10);
        var first = Coupon.builder().couponId(1).build();
        var second = Coupon.builder().couponId(2).build();
        var firstResponse = CouponResponse.builder().couponId(1).build();
        var secondResponse = CouponResponse.builder().couponId(2).build();
        when(coupons.searchCoupons(null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(first, second), pageable, 2));
        when(mapper.toCouponResponse(first)).thenReturn(firstResponse);
        when(mapper.toCouponResponse(second)).thenReturn(secondResponse);
        var count = mock(CouponUsageRepository.UsageCount.class);
        when(count.getCouponId()).thenReturn(1);
        when(count.getTotalUsage()).thenReturn(3L);
        when(usages.countUsageByCouponIds(List.of(1, 2))).thenReturn(List.of(count));

        var result = service.getAllCoupons(pageable, GetCouponsRequest.builder().build());
        assertEquals(3L, result.getItems().get(0).getTotalUsage());
        assertEquals(0L, result.getItems().get(1).getTotalUsage());
        verify(usages).countUsageByCouponIds(List.of(1, 2));
        verify(usages, never()).countUsage(any());
    }

    @Test
    void emptyPageDoesNotQueryUsage() {
        var pageable = PageRequest.of(0, 10);
        when(coupons.searchCoupons(null, null, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));
        assertEquals(0, service.getAllCoupons(pageable, GetCouponsRequest.builder().build()).getItems().size());
        verifyNoInteractions(usages);
    }
}
