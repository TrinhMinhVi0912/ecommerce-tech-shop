package com.trinhminhvi.techshop.features.product.recommendation;

import java.util.List;

import com.trinhminhvi.techshop.features.product.dto.response.ProductResponse;

public interface ProductRecommendationService {

    List<ProductResponse> getDetailRecommendations(Integer productId, Integer limit);

    List<ProductResponse> getHomeRecommendations(Integer limit);
}
