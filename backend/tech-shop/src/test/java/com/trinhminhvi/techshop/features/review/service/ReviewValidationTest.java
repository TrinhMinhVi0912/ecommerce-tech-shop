package com.trinhminhvi.techshop.features.review.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.review.dto.request.AddReviewRequest;
import com.trinhminhvi.techshop.features.review.dto.request.UpdateReviewRequest;
import com.trinhminhvi.techshop.features.review.mapper.ReviewMapper;
import com.trinhminhvi.techshop.features.review.repository.ReviewRepository;
import com.trinhminhvi.techshop.features.review.service.impl.ReviewServiceImpl;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

@ExtendWith(MockitoExtension.class)
class ReviewValidationTest {
    private static ValidatorFactory factory;
    @Mock private ReviewRepository reviews;
    @Mock private UserRepository users;
    @Mock private ProductRepository products;
    @Mock private ReviewMapper mapper;
    @InjectMocks private ReviewServiceImpl service;

    @BeforeAll
    static void initializeValidator() {
        factory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 1, 3, 5, 6})
    void ratingBoundsAreValidated(Integer rating) {
        boolean valid = rating >= 1 && rating <= 5;
        var validator = factory.getValidator();
        assertEquals(valid, validator.validate(AddReviewRequest.builder().rating(rating).build()).isEmpty());
        assertEquals(valid, validator.validate(UpdateReviewRequest.builder().rating(rating).build()).isEmpty());
    }

    // A review is expected to contain a star rating.
    @Test
    void ratingIsRequiredForCreate() {
        assertFalse(factory.getValidator().validate(AddReviewRequest.builder().comment("Good").build()).isEmpty());
    }

    @Test
    void ratingMayBeOmittedForUpdate() {
        assertTrue(factory.getValidator().validate(UpdateReviewRequest.builder().comment("Good").build()).isEmpty());
    }

    @Test
    void duplicateReviewIsRejected() {
        var user = User.builder().userId("user-1").build();
        var product = Product.builder().productId(2).build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
        when(products.findById(2)).thenReturn(Optional.of(product));
        when(reviews.existsByUserAndProduct(user, product)).thenReturn(true);
        var error = assertThrows(RuntimeException.class,
                () -> service.addReview("user-1", 2, AddReviewRequest.builder().rating(5).build()));
        assertEquals("You already review this product", error.getMessage());
        verify(reviews, never()).save(any());
    }

    @Test
    void missingProductIsReported() {
        when(users.findById("user-1")).thenReturn(Optional.of(User.builder().userId("user-1").build()));
        when(products.findById(2)).thenReturn(Optional.empty());
        var error = assertThrows(RuntimeException.class,
                () -> service.addReview("user-1", 2, AddReviewRequest.builder().rating(3).build()));
        assertEquals("product not found", error.getMessage());
        verifyNoInteractions(reviews);
    }

    @Test
    void updateMissingReviewIsRejected() {
        when(reviews.findByUserUserIdAndProductProductId("user-1", 2)).thenReturn(Optional.empty());
        var error = assertThrows(RuntimeException.class,
                () -> service.updateReview("user-1", 2, UpdateReviewRequest.builder().rating(4).build()));
        assertEquals("Review not found", error.getMessage());
        verify(reviews, never()).save(any());
    }

    @Test
    void updatingCommentPreservesExistingRating() {
        var review = com.trinhminhvi.techshop.features.review.entity.Review.builder().rating(4).comment("Old").build();
        when(reviews.findByUserUserIdAndProductProductId("user-1", 2)).thenReturn(Optional.of(review));
        service.updateReview("user-1", 2, UpdateReviewRequest.builder().comment("New").build());
        assertEquals(4, review.getRating());
        assertEquals("New", review.getComment());
    }

    @Test
    void emptySummaryContainsAllFiveRatings() {
        var page = PageRequest.of(0, 8);
        when(reviews.findAllByProduct(page, 2, null)).thenReturn(new PageImpl<>(List.of(), page, 0));
        when(reviews.getReviewSummary(2)).thenReturn(new Object[] {null, 0L});
        when(reviews.countRatingBreakdown(2)).thenReturn(List.of());
        var result = service.getReview(page, 2, null);
        assertEquals(0, result.getSummary().getAverageRating().signum());
        assertEquals(0, result.getSummary().getTotalReviews());
        assertEquals(5, result.getSummary().getRatingBreakdown().size());
        for (int rating = 1; rating <= 5; rating++) {
            assertEquals(0L, result.getSummary().getRatingBreakdown().get(rating));
        }
    }

    @Test
    void summaryRoundsAverageAndFillsMissingRatings() {
        var page = PageRequest.of(0, 8);
        when(reviews.findAllByProduct(page, 2, null)).thenReturn(new PageImpl<>(List.of(), page, 0));
        when(reviews.getReviewSummary(2)).thenReturn(new Object[] {4.25, 4L});
        when(reviews.countRatingBreakdown(2)).thenReturn(List.of(new Object[] {4, 3L}, new Object[] {5, 1L}));
        var summary = service.getReview(page, 2, null).getSummary();
        assertEquals(new BigDecimal("4.3"), summary.getAverageRating());
        assertEquals(3L, summary.getRatingBreakdown().get(4));
        assertEquals(0L, summary.getRatingBreakdown().get(1));
    }
}
