package com.trinhminhvi.techshop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.features.coupon.dto.request.GetCouponsRequest;
import com.trinhminhvi.techshop.features.coupon.entity.Coupon;
import com.trinhminhvi.techshop.features.coupon.enums.DiscountType;
import com.trinhminhvi.techshop.features.coupon.repository.CouponRepository;
import com.trinhminhvi.techshop.features.coupon.service.impl.CouponServiceImpl;
import com.trinhminhvi.techshop.features.product.dto.request.GetProductsRequest;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.service.impl.ProductServiceImpl;
import com.trinhminhvi.techshop.features.review.entity.Review;
import com.trinhminhvi.techshop.features.review.repository.ReviewRepository;
import com.trinhminhvi.techshop.features.user.repository.RoleRepository;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

@SpringBootTest
class MySqlReadQueryRegressionIntegrationTest {
    @Autowired private CouponRepository coupons;
    @Autowired private CouponServiceImpl couponService;
    @Autowired private ProductRepository products;
    @Autowired private ProductImageRepository productImages;
    @Autowired private ProductServiceImpl productService;
    @Autowired private ReviewRepository reviews;
    @Autowired private BrandRepository brands;
    @Autowired private CategoryRepository categories;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private jakarta.persistence.EntityManagerFactory entityManagerFactory;

    @Test
    void couponUsageCountQueryIsBatchedForOneCouponPage() {
        String suffix = suffix();
        Coupon coupon = coupons.saveAndFlush(Coupon.builder()
                .name("IT query coupon " + suffix).code("ITQ" + suffix)
                .discount(BigDecimal.ONE).discountType(DiscountType.FIXED)
                .minimumOrder(BigDecimal.ZERO).quantity(1)
                .startDate(LocalDateTime.now().minusDays(1)).expireDate(LocalDateTime.now().plusDays(1))
                .active(true).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build());
        try {
            Statistics statistics = statistics();
            statistics.clear();
            var page = couponService.getAllCoupons(PageRequest.of(0, 1),
                    GetCouponsRequest.builder().search(coupon.getCode()).pageNum(1).pageSize(1).build());
            long statements = statistics.getPrepareStatementCount();

            assertEquals(1, page.getTotalElements());
            assertEquals(1, page.getItems().size());
            assertEquals(0L, page.getItems().get(0).getTotalUsage());
            assertEquals(3, statements,
                    "one coupon page, one count, and one grouped usage query; independent of page size");
        } finally {
            coupons.deleteById(coupon.getCouponId());
        }
    }

    @Test
    void reviewPageFetchesUsersWithoutPerReviewQueries() {
        String suffix = suffix();
        var brand = brands.findAll().stream().findFirst().orElseThrow();
        var category = categories.findAll().stream().findFirst().orElseThrow();
        var role = roles.findAll().stream().findFirst().orElseThrow();
        Product product = products.saveAndFlush(Product.builder().brand(brand).category(category)
                .name("IT review query " + suffix).description("integration fixture")
                .basePrice(BigDecimal.TEN).createdAt(LocalDateTime.now()).isActive(true).build());
        List<Review> fixtureReviews = new ArrayList<>();
        List<User> fixtureUsers = new ArrayList<>();
        try {
            for (int i = 0; i < 4; i++) {
                User user = users.saveAndFlush(User.builder()
                        .email("it-review-" + suffix + "-" + i + "@example.test")
                        .userName("it_review_" + suffix + "_" + i).fullName("Review User " + i)
                        .password("integration-test").createdAt(LocalDateTime.now()).enabled(true).role(role).build());
                fixtureUsers.add(user);
                fixtureReviews.add(Review.builder().product(product).user(user).rating(5)
                        .comment("review " + i).build());
            }
            reviews.saveAllAndFlush(fixtureReviews);

            long smallPageQueries = reviewQueries(product.getProductId(), 2);
            long largePageQueries = reviewQueries(product.getProductId(), 3);

            assertEquals(5, smallPageQueries,
                    "review page, count, and the fixed eager user references must not grow per review");
            assertEquals(smallPageQueries, largePageQueries,
                    "query count must stay constant when page size grows");
        } finally {
            reviews.deleteAll(fixtureReviews);
            users.deleteAll(fixtureUsers);
            products.deleteById(product.getProductId());
        }
    }

    @Test
    void productPagesKeepQueryCountBoundedAndPreserveProductsWithoutThumbnails() {
        String suffix = suffix();
        var brand = brands.findAll().stream().findFirst().orElseThrow();
        var category = categories.findAll().stream().findFirst().orElseThrow();
        List<Product> fixtureProducts = new ArrayList<>();
        try {
            for (int i = 0; i < 51; i++) {
                fixtureProducts.add(products.saveAndFlush(Product.builder().brand(brand).category(category)
                        .name("IT page query " + suffix + " " + i).description("integration fixture")
                        .basePrice(BigDecimal.TEN).createdAt(LocalDateTime.now()).isActive(true).build()));
            }
            productImages.saveAllAndFlush(List.of(
                    ProductImage.builder().product(fixtureProducts.get(1)).imagePath("/it/non-thumb-" + suffix + ".jpg")
                            .isThumbnail(false).build(),
                    ProductImage.builder().product(fixtureProducts.get(2)).imagePath("/it/thumb-a-" + suffix + ".jpg")
                            .isThumbnail(true).build(),
                    ProductImage.builder().product(fixtureProducts.get(2)).imagePath("/it/thumb-b-" + suffix + ".jpg")
                            .isThumbnail(true).build()));

            long tenProductQueries = productPageQueries(suffix, 10);
            long fiftyProductQueries = productPageQueries(suffix, 50);
            assertEquals(tenProductQueries, fiftyProductQueries,
                    "page size must not increase SQL statements by product count");
            assertTrue(tenProductQueries <= 5,
                    "expected bounded page/count/thumbnail and shared reference queries, got " + tenProductQueries);

            var request = GetProductsRequest.builder().search("IT page query " + suffix).pageNum(1).pageSize(2).build();
            var firstPage = productService.getAllProductForCustomer(
                    PageRequest.of(0, 2, Sort.by("productId").ascending()), request);
            var secondPage = productService.getAllProductForCustomer(
                    PageRequest.of(1, 2, Sort.by("productId").ascending()),
                    GetProductsRequest.builder().search("IT page query " + suffix).pageNum(2).pageSize(2).build());

            assertEquals(51, firstPage.getTotalElements());
            assertEquals(51, secondPage.getTotalElements());
            assertEquals("/images/products/default.jpg", firstPage.getItems().get(0).getThumbnailImagePath());
            assertEquals("/images/products/default.jpg", firstPage.getItems().get(1).getThumbnailImagePath());
            assertEquals("/it/thumb-a-" + suffix + ".jpg", secondPage.getItems().get(0).getThumbnailImagePath());
        } finally {
            var fixtureIds = fixtureProducts.stream().map(Product::getProductId).collect(java.util.stream.Collectors.toSet());
            productImages.deleteAll(productImages.findAll().stream()
                    .filter(image -> fixtureIds.contains(image.getProduct().getProductId())).toList());
            products.deleteAll(fixtureProducts);
        }
    }

    private long reviewQueries(Integer productId, int pageSize) {
        Statistics statistics = statistics();
        statistics.clear();
        var page = reviews.findAllByProduct(PageRequest.of(0, pageSize), productId, null);
        page.getContent().forEach(review -> review.getUser().getFullName());
        assertEquals(4, page.getTotalElements());
        assertEquals(pageSize, page.getContent().size());
        return statistics.getPrepareStatementCount();
    }

    private long productPageQueries(String suffix, int pageSize) {
        Statistics statistics = statistics();
        statistics.clear();
        var response = productService.getAllProductForCustomer(
                PageRequest.of(0, pageSize, Sort.by("productId").ascending()),
                GetProductsRequest.builder().search("IT page query " + suffix)
                        .pageNum(1).pageSize(pageSize).build());
        assertEquals(pageSize, response.getItems().size());
        assertEquals(51, response.getTotalElements());
        return statistics.getPrepareStatementCount();
    }

    private Statistics statistics() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        return statistics;
    }

    private static String suffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }
}
