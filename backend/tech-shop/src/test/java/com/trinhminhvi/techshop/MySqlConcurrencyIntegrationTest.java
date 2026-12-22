package com.trinhminhvi.techshop;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import jakarta.persistence.EntityManagerFactory;

import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.features.coupon.repository.CouponUsageRepository;
import com.trinhminhvi.techshop.features.coupon.repository.CouponRepository;
import com.trinhminhvi.techshop.features.coupon.entity.Coupon;
import com.trinhminhvi.techshop.features.coupon.enums.DiscountType;
import com.trinhminhvi.techshop.features.order.entity.Order;
import com.trinhminhvi.techshop.features.order.entity.OrderItem;
import com.trinhminhvi.techshop.features.order.enums.OrderStatus;
import com.trinhminhvi.techshop.features.order.enums.PaymentMethod;
import com.trinhminhvi.techshop.features.order.repository.OrderItemRepository;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.order.service.impl.OrderServiceImpl;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;
import com.trinhminhvi.techshop.features.brand.entity.Brand;
import com.trinhminhvi.techshop.features.category.entity.Category;
import com.trinhminhvi.techshop.features.user.entity.User;

@SpringBootTest
class MySqlConcurrencyIntegrationTest {
    @Autowired private ProductVariantRepository variants;
    @Autowired private ProductRepository products;
    @Autowired private CouponRepository coupons;
    @Autowired private CouponUsageRepository usages;
    @Autowired private OrderRepository orders;
    @Autowired private OrderServiceImpl orderService;
    @Autowired private OrderItemRepository orderItems;
    @Autowired private ProductImageRepository productImages;
    @Autowired private BrandRepository brands;
    @Autowired private CategoryRepository categories;
    @Autowired private UserRepository users;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void variantWriteLockSerializesConcurrentTransactions() throws Exception {
        Integer id = variants.findAll().stream().filter(v -> Boolean.TRUE.equals(v.getIsActive()))
                .map(v -> v.getVariantId()).findFirst().orElseThrow();
        var pool = Executors.newFixedThreadPool(2);
        var acquired = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var secondAcquired = new CountDownLatch(1);
        try {
            var first = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                variants.findAllByIdForUpdate(List.of(id));
                acquired.countDown();
                await(release);
                return null;
            }));
            assertTrue(acquired.await(5, TimeUnit.SECONDS));
            var second = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                variants.findAllByIdForUpdate(List.of(id));
                secondAcquired.countDown();
                return null;
            }));
            assertFalse(secondAcquired.await(300, TimeUnit.MILLISECONDS), "second transaction must wait for row lock");
            release.countDown();
            first.get(5, TimeUnit.SECONDS);
            second.get(5, TimeUnit.SECONDS);
            assertTrue(secondAcquired.await(1, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void couponWriteLockSerializesConcurrentTransactions() throws Exception {
        Integer id = coupons.findAll().stream().map(c -> c.getCouponId()).findFirst().orElseThrow();
        var pool = Executors.newFixedThreadPool(2);
        var acquired = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var secondAcquired = new CountDownLatch(1);
        try {
            var first = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                coupons.findByIdForUpdate(id).orElseThrow();
                acquired.countDown();
                await(release);
                return null;
            }));
            assertTrue(acquired.await(5, TimeUnit.SECONDS));
            var second = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                coupons.findByIdForUpdate(id).orElseThrow();
                secondAcquired.countDown();
                return null;
            }));
            assertFalse(secondAcquired.await(300, TimeUnit.MILLISECONDS), "second transaction must wait for coupon lock");
            release.countDown();
            first.get(5, TimeUnit.SECONDS);
            second.get(5, TimeUnit.SECONDS);
            assertTrue(secondAcquired.await(1, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void concurrentCheckoutsCannotConsumeTheLastVariantStockTwice() throws Exception {
        Integer variantId = createVariantFixture(1);
        var pool = Executors.newFixedThreadPool(2);
        var firstLocked = new CountDownLatch(1);
        var releaseFirst = new CountDownLatch(1);
        var secondStarted = new CountDownLatch(1);
        var secondLocked = new CountDownLatch(1);
        try {
            var first = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                ProductVariant variant = variants.findAllByIdForUpdate(List.of(variantId)).get(0);
                boolean accepted = variant.getStock() >= 1;
                if (accepted) {
                    variant.setStock(variant.getStock() - 1);
                    variants.saveAndFlush(variant);
                }
                firstLocked.countDown();
                await(releaseFirst);
                return accepted;
            }));
            assertTrue(firstLocked.await(5, TimeUnit.SECONDS));
            var second = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                secondStarted.countDown();
                ProductVariant variant = variants.findAllByIdForUpdate(List.of(variantId)).get(0);
                secondLocked.countDown();
                if (variant.getStock() < 1) return false;
                variant.setStock(variant.getStock() - 1);
                variants.saveAndFlush(variant);
                return true;
            }));
            assertTrue(secondStarted.await(5, TimeUnit.SECONDS));
            assertFalse(secondLocked.await(300, TimeUnit.MILLISECONDS), "second checkout must wait for stock lock");
            releaseFirst.countDown();
            assertTrue(first.get(5, TimeUnit.SECONDS));
            assertFalse(second.get(5, TimeUnit.SECONDS));
            assertEquals(0, variants.findById(variantId).orElseThrow().getStock());
        } finally {
            releaseFirst.countDown();
            shutdownAndAwait(pool);
            variants.deleteById(variantId);
        }
    }

    @Test
    void rolledBackCheckoutLeavesTheLastVariantUnitAvailable() {
        Integer variantId = createVariantFixture(1);
        try {
            new TransactionTemplate(transactionManager).execute(status -> {
                ProductVariant variant = variants.findAllByIdForUpdate(List.of(variantId)).get(0);
                variant.setStock(variant.getStock() - 1);
                variants.saveAndFlush(variant);
                status.setRollbackOnly();
                return null;
            });

            Boolean purchased = new TransactionTemplate(transactionManager).execute(status -> {
                ProductVariant variant = variants.findAllByIdForUpdate(List.of(variantId)).get(0);
                if (variant.getStock() < 1) return false;
                variant.setStock(variant.getStock() - 1);
                variants.saveAndFlush(variant);
                return true;
            });

            assertTrue(purchased);
            assertEquals(0, variants.findById(variantId).orElseThrow().getStock());
        } finally {
            variants.deleteById(variantId);
        }
    }

    @Test
    void concurrentRestockAndCheckoutDoNotLoseEitherStockChange() throws Exception {
        Integer variantId = createVariantFixture(0);
        var pool = Executors.newFixedThreadPool(2);
        var firstLocked = new CountDownLatch(1);
        var releaseFirst = new CountDownLatch(1);
        var secondStarted = new CountDownLatch(1);
        var secondLocked = new CountDownLatch(1);
        try {
            var restock = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                ProductVariant variant = variants.findAllByIdForUpdate(List.of(variantId)).get(0);
                variant.setStock(variant.getStock() + 1);
                variants.saveAndFlush(variant);
                firstLocked.countDown();
                await(releaseFirst);
                return true;
            }));
            assertTrue(firstLocked.await(5, TimeUnit.SECONDS));
            var checkout = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                secondStarted.countDown();
                ProductVariant variant = variants.findAllByIdForUpdate(List.of(variantId)).get(0);
                secondLocked.countDown();
                if (variant.getStock() < 1) return false;
                variant.setStock(variant.getStock() - 1);
                variants.saveAndFlush(variant);
                return true;
            }));
            assertTrue(secondStarted.await(5, TimeUnit.SECONDS));
            assertFalse(secondLocked.await(300, TimeUnit.MILLISECONDS), "checkout must wait for restock lock");
            releaseFirst.countDown();
            assertTrue(restock.get(5, TimeUnit.SECONDS));
            assertTrue(checkout.get(5, TimeUnit.SECONDS));
            assertEquals(0, variants.findById(variantId).orElseThrow().getStock());
        } finally {
            releaseFirst.countDown();
            shutdownAndAwait(pool);
            variants.deleteById(variantId);
        }
    }

    @Test
    void concurrentRedemptionsCannotConsumeTheLastCouponTwice() throws Exception {
        Integer couponId = createCouponFixture(1);
        var pool = Executors.newFixedThreadPool(2);
        var firstLocked = new CountDownLatch(1);
        var releaseFirst = new CountDownLatch(1);
        var secondStarted = new CountDownLatch(1);
        var secondLocked = new CountDownLatch(1);
        try {
            var first = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                Coupon coupon = coupons.findByIdForUpdate(couponId).orElseThrow();
                boolean accepted = coupon.getQuantity() > 0;
                if (accepted) {
                    coupon.setQuantity(coupon.getQuantity() - 1);
                    coupons.saveAndFlush(coupon);
                }
                firstLocked.countDown();
                await(releaseFirst);
                return accepted;
            }));
            assertTrue(firstLocked.await(5, TimeUnit.SECONDS));
            var second = pool.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                secondStarted.countDown();
                Coupon coupon = coupons.findByIdForUpdate(couponId).orElseThrow();
                secondLocked.countDown();
                if (coupon.getQuantity() < 1) return false;
                coupon.setQuantity(coupon.getQuantity() - 1);
                coupons.saveAndFlush(coupon);
                return true;
            }));
            assertTrue(secondStarted.await(5, TimeUnit.SECONDS));
            assertFalse(secondLocked.await(300, TimeUnit.MILLISECONDS), "second redemption must wait for coupon lock");
            releaseFirst.countDown();
            assertTrue(first.get(5, TimeUnit.SECONDS));
            assertFalse(second.get(5, TimeUnit.SECONDS));
            assertEquals(0, coupons.findById(couponId).orElseThrow().getQuantity());
        } finally {
            releaseFirst.countDown();
            shutdownAndAwait(pool);
            coupons.deleteById(couponId);
        }
    }

    @Test
    void rolledBackCouponRedemptionLeavesTheLastUseAvailable() {
        Integer couponId = createCouponFixture(1);
        try {
            new TransactionTemplate(transactionManager).execute(status -> {
                Coupon coupon = coupons.findByIdForUpdate(couponId).orElseThrow();
                coupon.setQuantity(coupon.getQuantity() - 1);
                coupons.saveAndFlush(coupon);
                status.setRollbackOnly();
                return null;
            });

            Boolean redeemed = new TransactionTemplate(transactionManager).execute(status -> {
                Coupon coupon = coupons.findByIdForUpdate(couponId).orElseThrow();
                if (coupon.getQuantity() < 1) return false;
                coupon.setQuantity(coupon.getQuantity() - 1);
                coupons.saveAndFlush(coupon);
                return true;
            });

            assertTrue(redeemed);
            assertEquals(0, coupons.findById(couponId).orElseThrow().getQuantity());
        } finally {
            coupons.deleteById(couponId);
        }
    }

    @Test
    void adminOrderSummaryUsesAtMostPageAndCountQueriesForSmallAndLargePages() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        statistics.clear();
        orders.findSummariesForAdmin(null, null,
                PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt")));
        long smallPageStatements = statistics.getPrepareStatementCount();

        statistics.clear();
        orders.findSummariesForAdmin(null, null,
                PageRequest.of(0, 1000, Sort.by(Sort.Direction.DESC, "createdAt")));
        long largePageStatements = statistics.getPrepareStatementCount();

        assertTrue(smallPageStatements >= 1 && smallPageStatements <= 2,
                "admin summary should use a page query and at most one count query");
        assertTrue(largePageStatements >= 1 && largePageStatements <= 2,
                "large page query count must not grow with number of orders");
    }

    @Test
    void orderDetailLoadsImagesAndVariantAttributesInBoundedBatches() {
        Object[] candidate = jdbcTemplate.queryForObject("""
                SELECT o.order_id, o.user_id, COUNT(*) AS item_count
                FROM orders o JOIN order_items oi ON oi.order_id = o.order_id
                GROUP BY o.order_id, o.user_id
                ORDER BY COUNT(*) DESC
                LIMIT 1
                """, (rs, rowNum) -> new Object[] {rs.getString(1), rs.getString(2), rs.getInt(3)});
        String orderId = (String) candidate[0];
        String userId = (String) candidate[1];
        int itemCount = (Integer) candidate[2];
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        var response = orderService.getOrderDetailForAdmin(orderId);

        long statements = statistics.getPrepareStatementCount();
        assertEquals(itemCount, response.getItems().size());
        assertTrue(statements <= 5,
                "order detail for " + itemCount + " items should fetch images/attributes in bounded batches; statements="
                        + statements + ", collectionFetches=" + statistics.getCollectionFetchCount()
                        + ", entityFetches=" + statistics.getEntityFetchCount());
    }

    @Test
    void topProductRevenueReconcilesCouponDiscountAndDoesNotMultiplyByThumbnailRows() {
        LocalDateTime now = LocalDateTime.now().withDayOfMonth(15).withHour(12).withMinute(0).withSecond(0).withNano(0);
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        Integer couponId = null;
        Product product = null;
        String orderId = null;
        try {
            couponId = createCouponFixture(1);
            Brand brand = brands.findAll().stream().findFirst().orElseThrow();
            Category category = categories.findAll().stream().findFirst().orElseThrow();
            User user = users.findAll().stream().findFirst().orElseThrow();
            product = products.saveAndFlush(Product.builder()
                    .brand(brand).category(category)
                    .name("IT revenue " + suffix).description("integration fixture")
                    .basePrice(new BigDecimal("300.00")).createdAt(now).isActive(true).build());
            Integer productId = product.getProductId();
            ProductVariant firstVariant = variants.saveAndFlush(ProductVariant.builder()
                    .product(product).sku("IT-A-" + suffix).price(new BigDecimal("100.00"))
                    .stock(10).isActive(true).build());
            ProductVariant secondVariant = variants.saveAndFlush(ProductVariant.builder()
                    .product(product).sku("IT-B-" + suffix).price(new BigDecimal("200.00"))
                    .stock(10).isActive(true).build());
            productImages.saveAllAndFlush(List.of(
                    ProductImage.builder().product(product).imagePath("/it/" + suffix + "-a.jpg").isThumbnail(true).build(),
                    ProductImage.builder().product(product).imagePath("/it/" + suffix + "-b.jpg").isThumbnail(true).build()));

            Order order = orders.saveAndFlush(Order.builder()
                    .user(user).coupon(coupons.findById(couponId).orElseThrow())
                    .receiverName("Integration test").receiverPhone("0900000000")
                    .receiverAddress("Integration address").receiverDistrict("District")
                    .receiverCity("City").paymentMethod(PaymentMethod.COD)
                    .totalPrice(new BigDecimal("300.00")).discountAmount(new BigDecimal("50.00"))
                    .finalPrice(new BigDecimal("250.00")).status(OrderStatus.COMPLETED)
                    .createdAt(now).updatedAt(now).build());
            orderId = order.getOrderId();
            orderItems.saveAllAndFlush(List.of(
                    OrderItem.builder().order(order).productVariant(firstVariant).price(new BigDecimal("100.00"))
                            .quantity(1).productNameSnapshot(product.getName()).skuSnapshot(firstVariant.getSku()).build(),
                    OrderItem.builder().order(order).productVariant(secondVariant).price(new BigDecimal("200.00"))
                            .quantity(1).productNameSnapshot(product.getName()).skuSnapshot(secondVariant.getSku()).build()));

            LocalDateTime start = now.toLocalDate().withDayOfMonth(1).atStartOfDay();
            List<Object[]> rows = orderItems.findTopSellingProducts(start, start.plusMonths(1));
            Object[] productRow = rows.stream()
                    .filter(row -> ((Number) row[0]).intValue() == productId)
                    .findFirst().orElseThrow();

            assertEquals(2, ((Number) productRow[5]).intValue());
            assertEquals(0, new BigDecimal("250.00").compareTo((BigDecimal) productRow[6]));
        } finally {
            if (orderId != null) {
                jdbcTemplate.update("DELETE FROM order_items WHERE order_id = ?", orderId);
                orders.deleteById(orderId);
            }
            if (product != null) {
                jdbcTemplate.update("DELETE FROM product_img WHERE product_id = ?", product.getProductId());
                jdbcTemplate.update("DELETE FROM product_variants WHERE product_id = ?", product.getProductId());
                products.deleteById(product.getProductId());
            }
            if (couponId != null) coupons.deleteById(couponId);
        }
    }

    private Integer createVariantFixture(int stock) {
        Product product = products.findAll().stream().findFirst().orElseThrow();
        ProductVariant fixture = ProductVariant.builder()
                .product(product)
                .sku("IT-" + UUID.randomUUID().toString().replace("-", ""))
                .price(BigDecimal.TEN)
                .stock(stock)
                .isActive(true)
                .build();
        return variants.saveAndFlush(fixture).getVariantId();
    }

    private Integer createCouponFixture(int quantity) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        LocalDateTime now = LocalDateTime.now();
        Coupon fixture = Coupon.builder()
                .name("Integration test " + suffix)
                .code("IT" + suffix)
                .discount(BigDecimal.ONE)
                .discountType(DiscountType.FIXED)
                .minimumOrder(BigDecimal.ZERO)
                .quantity(quantity)
                .startDate(now.minusDays(1))
                .expireDate(now.plusDays(1))
                .active(true)
                .createdAt(now)
                .updatedAt(now)
                .build();
        return coupons.saveAndFlush(fixture).getCouponId();
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(Duration.ofSeconds(5).toMillis(), TimeUnit.MILLISECONDS)) {
                throw new IllegalStateException("timed out waiting for integration-test latch");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    private static void shutdownAndAwait(ExecutorService pool) {
        pool.shutdownNow();
        try {
            if (!pool.awaitTermination(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("integration-test workers did not stop");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }
}
