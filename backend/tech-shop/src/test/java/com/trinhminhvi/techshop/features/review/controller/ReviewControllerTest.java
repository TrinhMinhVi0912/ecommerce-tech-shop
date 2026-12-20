package com.trinhminhvi.techshop.features.review.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import com.trinhminhvi.techshop.features.review.dto.request.AddReviewRequest;
import com.trinhminhvi.techshop.features.review.dto.request.GetReviewsRequest;
import com.trinhminhvi.techshop.features.review.dto.request.UpdateReviewRequest;
import com.trinhminhvi.techshop.features.review.dto.response.AddReviewResponse;
import com.trinhminhvi.techshop.features.review.dto.response.ProductReviewResponse;
import com.trinhminhvi.techshop.features.review.dto.response.UpdateReviewResponse;
import com.trinhminhvi.techshop.features.review.service.ReviewService;
import com.trinhminhvi.techshop.security.CustomUserDetails;
import com.trinhminhvi.techshop.security.JwtService;

class ReviewControllerTest {
    private final ReviewService service = mock(ReviewService.class);
    private final CustomUserDetails user = mock(CustomUserDetails.class);
    private ReviewController controller;

    @BeforeEach
    void setUp() {
        when(user.getUserId()).thenReturn("user-1");
        controller = new ReviewController(service, mock(JwtService.class));
    }

    // GET /reviews/{productId}
    @ParameterizedTest
    @CsvSource({"1, 8", "3, 5"})
    void listPassesPagination(int page, int size) {
        var request = new GetReviewsRequest();
        request.setPageNum(page);
        request.setPageSize(size);
        var response = ProductReviewResponse.builder().build();
        when(service.getReview(any(), eq(4), isNull())).thenReturn(response);
        var result = controller.getProductReview(4, request, new MockHttpServletRequest());
        assertTrue(result.isSuccess());
        assertSame(response, result.getData());
        verify(service).getReview(argThat(p -> p.getPageNumber() == page - 1 && p.getPageSize() == size), eq(4), isNull());
    }

    @Test
    void listPropagatesServiceFailure() {
        when(service.getReview(any(), eq(99), isNull())).thenThrow(new RuntimeException("Product not found"));
        assertThrows(RuntimeException.class, () -> controller.getProductReview(
                99, new GetReviewsRequest(), new MockHttpServletRequest()));
    }

    // POST /reviews/{productId}
    @ParameterizedTest
    @ValueSource(ints = {1, 5})
    void addReturnsReview(int rating) {
        var request = AddReviewRequest.builder().rating(rating).comment("Review").build();
        var response = AddReviewResponse.builder().reviewId(2).rating(rating).build();
        when(service.addReview("user-1", 4, request)).thenReturn(response);
        var result = controller.addReview(request, 4, user);
        assertTrue(result.isSuccess());
        assertSame(response, result.getData());
    }

    @Test
    void addPropagatesServiceFailure() {
        var request = AddReviewRequest.builder().rating(4).build();
        when(service.addReview("user-1", 4, request)).thenThrow(new RuntimeException("Cannot add review"));
        assertThrows(RuntimeException.class, () -> controller.addReview(request, 4, user));
    }

    // PUT /reviews/{productId}
    @ParameterizedTest
    @ValueSource(ints = {2, 5})
    void updateReturnsReview(int rating) {
        var request = UpdateReviewRequest.builder().rating(rating).comment("Updated").build();
        var response = UpdateReviewResponse.builder().reviewId(2).rating(rating).build();
        when(service.updateReview("user-1", 4, request)).thenReturn(response);
        var result = controller.updateReview(4, request, user);
        assertTrue(result.isSuccess());
        assertSame(response, result.getData());
    }

    @Test
    void updatePropagatesServiceFailure() {
        var request = UpdateReviewRequest.builder().rating(4).build();
        when(service.updateReview("user-1", 4, request)).thenThrow(new RuntimeException("Review not found"));
        assertThrows(RuntimeException.class, () -> controller.updateReview(4, request, user));
    }

    // DELETE /reviews/{productId}
    @ParameterizedTest
    @ValueSource(ints = {2, 8})
    void deleteDelegatesProductId(int id) {
        assertTrue(controller.deleteReview(id, user).isSuccess());
        verify(service).deleteReview("user-1", id);
    }

    @Test
    void deletePropagatesServiceFailure() {
        doThrow(new RuntimeException("Review not found")).when(service).deleteReview("user-1", 99);
        assertThrows(RuntimeException.class, () -> controller.deleteReview(99, user));
    }
}
