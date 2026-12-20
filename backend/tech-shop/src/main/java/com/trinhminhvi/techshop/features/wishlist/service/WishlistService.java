package com.trinhminhvi.techshop.features.wishlist.service;

import java.util.List;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.features.wishlist.dto.request.GetMyWishlistRequest;
import com.trinhminhvi.techshop.features.wishlist.dto.response.WishlistResponse;

public interface WishlistService {
    void addToWishlist(
            String userId,
            Integer productId);

    void removeFromWishlist(
            String userId,
            Integer productId);

    PageableResponse<List<WishlistResponse>> getMyWishlist(
            String userId,
            GetMyWishlistRequest request);
}
