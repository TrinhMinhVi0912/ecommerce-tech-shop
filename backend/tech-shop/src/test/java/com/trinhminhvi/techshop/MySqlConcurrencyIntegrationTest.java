package com.trinhminhvi.techshop;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.trinhminhvi.techshop.features.coupon.repository.CouponRepository;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;
import com.trinhminhvi.techshop.features.coupon.repository.CouponUsageRepository;

@SpringBootTest
class MySqlConcurrencyIntegrationTest {
    @Autowired private ProductVariantRepository variants;
    @Autowired private CouponRepository coupons;
    @Autowired private CouponUsageRepository usages;
    @Autowired private OrderRepository orders;
    @Autowired private UserRepository users;
    @Autowired private PlatformTransactionManager transactionManager;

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
}
