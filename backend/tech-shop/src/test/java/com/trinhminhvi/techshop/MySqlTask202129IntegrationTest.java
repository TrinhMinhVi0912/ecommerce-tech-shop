package com.trinhminhvi.techshop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.trinhminhvi.techshop.features.brand.repository.BrandRepository;
import com.trinhminhvi.techshop.features.category.entity.Category;
import com.trinhminhvi.techshop.features.category.repository.CategoryRepository;
import com.trinhminhvi.techshop.features.dashboard.service.impl.DashboardServiceImpl;
import com.trinhminhvi.techshop.features.dashboard.dto.request.OrderStatisticsRequest;
import com.trinhminhvi.techshop.features.dashboard.enums.DashboardPeriod;
import com.trinhminhvi.techshop.features.order.entity.Order;
import com.trinhminhvi.techshop.features.order.entity.OrderItem;
import com.trinhminhvi.techshop.features.order.enums.OrderStatus;
import com.trinhminhvi.techshop.features.order.enums.PaymentMethod;
import com.trinhminhvi.techshop.features.order.repository.OrderItemRepository;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.order.service.impl.OrderServiceImpl;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

@SpringBootTest
class MySqlTask202129IntegrationTest {
    @Autowired private CategoryRepository categories;
    @Autowired private OrderRepository orders;
    @Autowired private OrderItemRepository orderItems;
    @Autowired private ProductRepository products;
    @Autowired private ProductVariantRepository variants;
    @Autowired private UserRepository users;
    @Autowired private BrandRepository brands;
    @Autowired private OrderServiceImpl orderService;
    @Autowired private DashboardServiceImpl dashboardService;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void recursiveCategoryQueryHandlesDeepTreeAndCycleWithoutDuplicateIds() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        List<Category> chain = new ArrayList<>();
        try {
            Category parent = null;
            for (int i = 0; i < 40; i++) {
                Category category = categories.saveAndFlush(Category.builder()
                        .name("IT category " + suffix + " " + i)
                        .category(parent)
                        .build());
                chain.add(category);
                parent = category;
            }

            Category root = chain.get(0);
            root.setCategory(chain.get(chain.size() - 1));
            categories.saveAndFlush(root);

            List<Integer> allIds = categories.findAllCategoryIdsByParentId(root.getCategoryId());
            List<Integer> childIds = categories.findChildrenCategoryIds(root.getCategoryId());

            assertEquals(chain.size(), allIds.size());
            assertEquals(chain.size(), new HashSet<>(allIds).size());
            assertEquals(chain.size() - 1, childIds.size());
            assertTrue(childIds.contains(chain.get(chain.size() - 1).getCategoryId()));
        } finally {
            if (!chain.isEmpty()) {
                Category root = categories.findById(chain.get(0).getCategoryId()).orElse(null);
                if (root != null) {
                    root.setCategory(null);
                    categories.saveAndFlush(root);
                }
                for (int i = chain.size() - 1; i >= 0; i--) {
                    categories.deleteById(chain.get(i).getCategoryId());
                }
            }
        }
    }

    @Test
    void isoWeekYearKeepsDecemberAndJanuaryBoundaryInPreviousWeekYear() {
        long before2020Week53 = weekCount(2020, 53);
        long before2021 = totalWeekOrders(2021);
        String firstId = null;
        String secondId = null;
        try {
            User user = users.findAll().stream().findFirst().orElseThrow();
            firstId = saveCompletedOrder(user, LocalDateTime.of(2020, 12, 31, 12, 0));
            secondId = saveCompletedOrder(user, LocalDateTime.of(2021, 1, 1, 12, 0));

            assertEquals(before2020Week53 + 2, weekCount(2020, 53));
            assertEquals(before2021, totalWeekOrders(2021));
            var result = dashboardService.getOrderStatistics(new OrderStatisticsRequest(DashboardPeriod.WEEK, 2020));
            assertEquals(53, result.getItems().size());
            assertEquals(before2020Week53 + 2, result.getItems().get(52).getTotalOrders());
        } finally {
            if (firstId != null) orders.deleteById(firstId);
            if (secondId != null) orders.deleteById(secondId);
        }
    }

    @Test
    void orderItemSnapshotSurvivesProductAndVariantEdits() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        Product product = null;
        ProductVariant variant = null;
        String orderId = null;
        try {
            User user = users.findAll().stream().findFirst().orElseThrow();
            var brand = brands.findAll().stream().findFirst().orElseThrow();
            var category = categories.findAll().stream().findFirst().orElseThrow();
            LocalDateTime now = LocalDateTime.now();
            product = products.saveAndFlush(Product.builder()
                    .brand(brand).category(category)
                    .name("Current name " + suffix).description("snapshot fixture")
                    .basePrice(new BigDecimal("700.00")).createdAt(now).isActive(true).build());
            variant = variants.saveAndFlush(ProductVariant.builder()
                    .product(product).sku("CURRENT-" + suffix).price(new BigDecimal("700.00"))
                    .stock(3).isActive(true).build());
            Order order = orders.saveAndFlush(Order.builder()
                    .user(user).receiverName("Snapshot test").receiverPhone("0900000000")
                    .receiverAddress("Snapshot address").receiverDistrict("District").receiverCity("City")
                    .paymentMethod(PaymentMethod.COD).totalPrice(new BigDecimal("700.00"))
                    .discountAmount(BigDecimal.ZERO).finalPrice(new BigDecimal("700.00"))
                    .status(OrderStatus.PENDING).createdAt(now).updatedAt(now).build());
            orderId = order.getOrderId();
            orderItems.saveAndFlush(OrderItem.builder()
                    .order(order).productVariant(variant).price(new BigDecimal("700.00")).quantity(1)
                    .productNameSnapshot("Name at purchase")
                    .skuSnapshot("SKU-AT-PURCHASE")
                    .attributesSnapshot("[{\"attributeName\":\"RAM\",\"value\":\"16GB\"}]")
                    .build());

            product.setName("Renamed after purchase " + suffix);
            products.saveAndFlush(product);
            variant.setSku("SKU-AFTER-PURCHASE");
            variants.saveAndFlush(variant);

            var detail = orderService.getOrderDetailForAdmin(orderId);
            var item = detail.getItems().get(0);
            assertEquals("Name at purchase", item.getProductName());
            assertEquals("SKU-AT-PURCHASE", item.getSku());
            assertEquals(0, new BigDecimal("700.00").compareTo(item.getPrice()));
            assertEquals("RAM", item.getAttributes().get(0).getAttributeName());
            assertEquals("16GB", item.getAttributes().get(0).getValue());
        } finally {
            if (orderId != null) {
                jdbcTemplate.update("DELETE FROM order_items WHERE order_id = ?", orderId);
                orders.deleteById(orderId);
            }
            if (variant != null) variants.deleteById(variant.getVariantId());
            if (product != null) products.deleteById(product.getProductId());
        }
    }

    private String saveCompletedOrder(User user, LocalDateTime createdAt) {
        return orders.saveAndFlush(Order.builder()
                .user(user).receiverName("ISO test").receiverPhone("0900000000")
                .receiverAddress("ISO address").receiverDistrict("District").receiverCity("City")
                .paymentMethod(PaymentMethod.COD).totalPrice(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO).finalPrice(BigDecimal.ZERO)
                .status(OrderStatus.COMPLETED).createdAt(createdAt).updatedAt(createdAt).build())
                .getOrderId();
    }

    private long weekCount(int year, int week) {
        return dashboardService.getOrderStatistics(new OrderStatisticsRequest(DashboardPeriod.WEEK, year))
                .getItems().get(week - 1).getTotalOrders();
    }

    private long totalWeekOrders(int year) {
        return dashboardService.getOrderStatistics(new OrderStatisticsRequest(DashboardPeriod.WEEK, year))
                .getItems().stream().mapToLong(item -> item.getTotalOrders()).sum();
    }
}
