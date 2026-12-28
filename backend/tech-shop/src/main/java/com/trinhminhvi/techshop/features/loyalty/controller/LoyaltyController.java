package com.trinhminhvi.techshop.features.loyalty.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.features.loyalty.dto.response.LoyaltySummaryResponse;
import com.trinhminhvi.techshop.features.loyalty.service.LoyaltyService;
import com.trinhminhvi.techshop.security.CustomUserDetails;

import lombok.RequiredArgsConstructor;

@RestController
@CrossOrigin("*")
@RequiredArgsConstructor
public class LoyaltyController {

    private final LoyaltyService loyaltyService;

    @GetMapping("/loyalty/me")
    public ApiResponse<LoyaltySummaryResponse> getMyLoyalty(
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ApiResponse.success(
                loyaltyService.getSummary(currentUser.getUserId()),
                "Get loyalty points summary successfully.");
    }

    @GetMapping("/admin/loyalty/users/{userId}")
    public ApiResponse<LoyaltySummaryResponse> getUserLoyaltyForAdmin(
            @PathVariable String userId) {
        return ApiResponse.success(
                loyaltyService.getSummary(userId),
                "Get user loyalty points summary successfully.");
    }
}
