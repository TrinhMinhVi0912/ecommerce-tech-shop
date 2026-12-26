package com.trinhminhvi.techshop.features.flashsale.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.features.flashsale.dto.request.CreateFlashSaleRequest;
import com.trinhminhvi.techshop.features.flashsale.dto.response.FlashSaleCampaignResponse;
import com.trinhminhvi.techshop.features.flashsale.service.FlashSaleService;

import lombok.RequiredArgsConstructor;

@RestController
@CrossOrigin("*")
@RequiredArgsConstructor
public class FlashSaleController {

    private final FlashSaleService flashSaleService;

    @GetMapping("/flash-sales/active")
    public ApiResponse<List<FlashSaleCampaignResponse>> getActiveFlashSales() {
        return ApiResponse.success(
                flashSaleService.getActiveCampaigns(LocalDateTime.now()),
                "Get active flash sales successfully");
    }

    @PostMapping("/admin/flash-sales")
    public ApiResponse<FlashSaleCampaignResponse> createCampaign(
            @RequestBody @Validated CreateFlashSaleRequest request) {
        return ApiResponse.success(
                flashSaleService.createCampaign(request),
                "Flash sale campaign created successfully");
    }
}
