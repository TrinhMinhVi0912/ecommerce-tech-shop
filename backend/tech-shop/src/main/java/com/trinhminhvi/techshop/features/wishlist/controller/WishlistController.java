package com.trinhminhvi.techshop.features.wishlist.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.security.CustomUserDetails;
import com.trinhminhvi.techshop.security.JwtService;
import com.trinhminhvi.techshop.features.wishlist.dto.request.GetMyWishlistRequest;
import com.trinhminhvi.techshop.features.wishlist.dto.response.WishlistResponse;
import com.trinhminhvi.techshop.features.wishlist.service.WishlistService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/wishlist")
@RequiredArgsConstructor
@CrossOrigin("*")
public class WishlistController {

    private final WishlistService wishlistService;

    private final JwtService jwtService;

    @PostMapping("/{productId}")
    public ApiResponse<Void> addToWishlist(
            @PathVariable Integer productId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        wishlistService.addToWishlist(currentUser.getUserId(), productId);

        return ApiResponse.<Void>builder()
                .success(true)
                .message("Add product to wishlist successfully.")
                .build();
    }

    @DeleteMapping("/{productId}")
    public ApiResponse<Void> removeFromWishlist(
            @PathVariable Integer productId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        wishlistService.removeFromWishlist(currentUser.getUserId(), productId);

        return ApiResponse.<Void>builder()
                .success(true)
                .message("Remove product from wishlist successfully.")
                .build();
    }

    @GetMapping
    public ApiResponse<PageableResponse<List<WishlistResponse>>> getMyWishlist(
            GetMyWishlistRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        return ApiResponse.<PageableResponse<List<WishlistResponse>>>builder()
                .success(true)
                .message("Get wishlist successfully.")
                .data(wishlistService.getMyWishlist(currentUser.getUserId(), request))
                .build();
    }

}
