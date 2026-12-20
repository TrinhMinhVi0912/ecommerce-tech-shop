package com.trinhminhvi.techshop.features.wishlist.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.features.wishlist.dto.request.GetMyWishlistRequest;
import com.trinhminhvi.techshop.features.wishlist.dto.response.WishlistResponse;
import com.trinhminhvi.techshop.features.wishlist.service.WishlistService;
import com.trinhminhvi.techshop.security.CustomUserDetails;
import com.trinhminhvi.techshop.security.JwtService;

class WishlistControllerTest {
    private final WishlistService service = mock(WishlistService.class);
    private final CustomUserDetails user = mock(CustomUserDetails.class);
    private WishlistController controller;

    @BeforeEach
    void setUp() {
        when(user.getUserId()).thenReturn("user-1");
        controller = new WishlistController(service, mock(JwtService.class));
    }

    // POST /wishlist/{productId}
    @ParameterizedTest
    @ValueSource(ints = {1, 7})
    void addDelegatesProductId(int id) {
        assertTrue(controller.addToWishlist(id, user).isSuccess());
        verify(service).addToWishlist("user-1", id);
    }

    @Test
    void addPropagatesServiceFailure() {
        doThrow(new RuntimeException("Product not found")).when(service).addToWishlist("user-1", 99);
        assertThrows(RuntimeException.class, () -> controller.addToWishlist(99, user));
    }

    // DELETE /wishlist/{productId}
    @ParameterizedTest
    @ValueSource(ints = {2, 8})
    void removeDelegatesProductId(int id) {
        assertTrue(controller.removeFromWishlist(id, user).isSuccess());
        verify(service).removeFromWishlist("user-1", id);
    }

    @Test
    void removePropagatesServiceFailure() {
        doThrow(new RuntimeException("Wishlist item not found")).when(service).removeFromWishlist("user-1", 99);
        assertThrows(RuntimeException.class, () -> controller.removeFromWishlist(99, user));
    }

    // GET /wishlist
    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void listReturnsRequestedPage(int page) {
        var request = new GetMyWishlistRequest();
        request.setPageNum(page);
        PageableResponse<List<WishlistResponse>> data = PageableResponse.<List<WishlistResponse>>builder()
                .pageNum(page).items(List.of()).build();
        when(service.getMyWishlist("user-1", request)).thenReturn(data);
        var result = controller.getMyWishlist(request, user);
        assertTrue(result.isSuccess());
        assertSame(data, result.getData());
        verify(service).getMyWishlist("user-1", request);
    }

    @Test
    void listPropagatesServiceFailure() {
        var request = new GetMyWishlistRequest();
        when(service.getMyWishlist("user-1", request)).thenThrow(new RuntimeException("Wishlist unavailable"));
        assertThrows(RuntimeException.class, () -> controller.getMyWishlist(request, user));
    }
}
