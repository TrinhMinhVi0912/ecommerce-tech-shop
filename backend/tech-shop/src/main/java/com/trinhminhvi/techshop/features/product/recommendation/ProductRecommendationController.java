package com.trinhminhvi.techshop.features.product.recommendation;

import java.util.List;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/products")
@CrossOrigin("*")
@RequiredArgsConstructor
public class ProductRecommendationController {

    private final ProductRecommendationService recommendationService;

    @GetMapping("/recommendations")
    public ApiResponse<List<ProductResponse>> getHomeRecommendations(
            @RequestParam(required = false, defaultValue = "8") Integer limit) {
        return ApiResponse.success(
                recommendationService.getHomeRecommendations(limit),
                "Get home recommendations successfully.");
    }

    @GetMapping("/{productId}/recommendations")
    public ApiResponse<List<ProductResponse>> getDetailRecommendations(
            @PathVariable Integer productId,
            @RequestParam(required = false, defaultValue = "8") Integer limit) {
        return ApiResponse.success(
                recommendationService.getDetailRecommendations(productId, limit),
                "Get product recommendations successfully.");
    }
}
