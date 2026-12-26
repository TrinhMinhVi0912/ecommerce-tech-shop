package com.trinhminhvi.techshop.features.review.service.impl;

import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.review.dto.request.AddReviewRequest;
import com.trinhminhvi.techshop.features.review.dto.request.UpdateReviewRequest;
import com.trinhminhvi.techshop.features.review.dto.response.AddReviewResponse;
import com.trinhminhvi.techshop.features.review.dto.response.ProductReviewResponse;
import com.trinhminhvi.techshop.features.review.dto.response.ReviewResponse;
import com.trinhminhvi.techshop.features.review.dto.response.SummaryReviewProduct;
import com.trinhminhvi.techshop.features.review.dto.response.UpdateReviewResponse;
import com.trinhminhvi.techshop.features.review.entity.Review;
import com.trinhminhvi.techshop.features.review.mapper.ReviewMapper;
import com.trinhminhvi.techshop.features.review.repository.ReviewRepository;
import com.trinhminhvi.techshop.features.review.service.ReviewService;
import com.trinhminhvi.techshop.features.user.dto.response.UserResponse;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

        private final ReviewRepository reviewRepository;
        private final UserRepository userRepository;
        private final ProductRepository productRepository;

        private final ReviewMapper reviewMapper;

        @Override
        @Transactional(readOnly = true)
        public ProductReviewResponse getReview(Pageable pageable, Integer productId, String userId) {

                Page<Review> pageProductReviewResponse = reviewRepository.findAllByProduct(pageable, productId, userId);

                List<ReviewResponse> listProductReviewResponse = pageProductReviewResponse
                                .getContent()
                                .stream()
                                .map(
                                                rw -> {
                                                        ReviewResponse reviewResponse = ReviewResponse.builder()
                                                                        .reviewId(rw.getReviewId())
                                                                        .rating(rw.getRating())
                                                                        .comment(rw.getComment())
                                                                        .createdAt(rw.getCreatedAt())
                                                                        .user(UserResponse.builder()
                                                                                        .userId(rw.getUser()
                                                                                                        .getUserId())
                                                                                        .fullName(rw.getUser()
                                                                                                        .getFullName())
                                                                                        .avatarUrl(rw.getUser()
                                                                                                        .getAvatarPath())
                                                                                        .build())
                                                                        .build();
                                                        return reviewResponse;
                                                })
                                .toList();

                Object result = reviewRepository.getReviewSummary(productId);

                Object[] summaryData = (Object[]) result;

                BigDecimal averageRating = summaryData[0] != null
                                ? BigDecimal.valueOf(
                                                ((Number) summaryData[0]).doubleValue())
                                                .setScale(1, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO;

                Long totalReviews = summaryData[1] != null
                                ? ((Number) summaryData[1]).longValue()
                                : 0L;

                List<Object[]> breakdownData = reviewRepository.countRatingBreakdown(productId);

                // Khởi tạo Map
                Map<Integer, Long> ratingBreakdown = new HashMap<>();

                ratingBreakdown.put(1, 0L);
                ratingBreakdown.put(2, 0L);
                ratingBreakdown.put(3, 0L);
                ratingBreakdown.put(4, 0L);
                ratingBreakdown.put(5, 0L);

                // Cập nhật giá trị
                for (Object[] row : breakdownData) {

                        Integer rating = (Integer) row[0];
                        Long count = (Long) row[1];

                        ratingBreakdown.put(rating, count);
                }

                SummaryReviewProduct summary = SummaryReviewProduct.builder()
                                .averageRating(averageRating)
                                .totalReviews(totalReviews.intValue())
                                .ratingBreakdown(ratingBreakdown)
                                .build();

                return ProductReviewResponse.builder()
                                .summary(summary)
                                .reviews(PageableResponse.<List<ReviewResponse>>builder()
                                                .pageNum(pageProductReviewResponse.getNumber() + 1)
                                                .pageSize(pageProductReviewResponse.getSize())
                                                .totalElements(pageProductReviewResponse.getTotalElements())
                                                .totalPages(pageProductReviewResponse.getTotalPages())
                                                .items(listProductReviewResponse)
                                                .build())
                                .build();
        }

        @Transactional
        @Override
        public AddReviewResponse addReview(String userId, Integer productId, AddReviewRequest addReviewRequest) {

                // lay user thong qua userid
                User user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

                // lay product thong qua productid -> thuong lay tren thanh url
                Product product = productRepository.findById(productId)
                                .orElseThrow(() -> new NotFoundException(ErrorCode.PRODUCT_NOT_FOUND));

                // kiem tra xem user da review chua
                if (reviewRepository.existsByUserAndProduct(user, product)) {
                        throw new ConflictException(ErrorCode.YOU_ALREADY_REVIEW_THIS_PRODUCT);
                }

                Review review = Review.builder()
                                .comment(addReviewRequest.getComment())
                                .rating(addReviewRequest.getRating())
                                .user(user)
                                .product(product)
                                .build();

                Review reviewSave = reviewRepository.save(review);

                // return AddReviewResponse.builder()
                // .userName(user.getUserName())
                // .reviewId(reviewSave.getReviewId())
                // .rating(reviewSave.getRating())
                // .comment(reviewSave.getComment())
                // .createdAt(reviewSave.getCreatedAt())
                // .build();

                return reviewMapper.toAddReviewResponse(reviewSave);
        }


        @Override
        @Transactional
        public UpdateReviewResponse updateReview(String userId, Integer productId,
                        UpdateReviewRequest updateReviewRequest) {

                Review review = reviewRepository.findByUserUserIdAndProductProductId(userId, productId)
                                .orElseThrow(() -> new NotFoundException(ErrorCode.REVIEW_NOT_FOUND));

                if (updateReviewRequest.getRating() != null) {
                        review.setRating(updateReviewRequest.getRating());
                }
                if (updateReviewRequest.getComment() != null) {
                        review.setComment(updateReviewRequest.getComment());
                }

                Review updatedReview = reviewRepository.save(review);

                return reviewMapper.toUpdateReviewResponse(updatedReview);

        }

        @Override
        @Transactional
        public void deleteReview(String userId, Integer productId) {
                reviewRepository.deleteByUserUserIdAndProductProductId(userId, productId); 
        }

}
