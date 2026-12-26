package com.trinhminhvi.techshop.features.order.service.impl;

import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.InternalServerException;
import com.trinhminhvi.techshop.exception.NotFoundException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trinhminhvi.techshop.util.Money;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.trinhminhvi.techshop.features.cart.entity.Cart;
import com.trinhminhvi.techshop.features.cart.entity.CartItem;
import com.trinhminhvi.techshop.features.cart.repository.CartItemRepository;
import com.trinhminhvi.techshop.features.cart.repository.CartRepository;
import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.features.coupon.entity.Coupon;
import com.trinhminhvi.techshop.features.coupon.CouponCodes;
import com.trinhminhvi.techshop.features.coupon.entity.CouponUsage;
import com.trinhminhvi.techshop.features.coupon.enums.DiscountType;
import com.trinhminhvi.techshop.features.coupon.repository.CouponRepository;
import com.trinhminhvi.techshop.features.coupon.repository.CouponUsageRepository;
import com.trinhminhvi.techshop.features.order.dto.internal.CheckoutAddress;
import com.trinhminhvi.techshop.features.order.dto.internal.PriceSummary;
import com.trinhminhvi.techshop.features.order.dto.request.CheckoutRequest;
import com.trinhminhvi.techshop.features.order.dto.request.GetMyOrdersRequest;
import com.trinhminhvi.techshop.features.order.dto.request.GetOrdersRequest;
import com.trinhminhvi.techshop.features.order.dto.request.NewAddressRequest;
import com.trinhminhvi.techshop.features.order.dto.request.UpdateOrderStatusRequest;
import com.trinhminhvi.techshop.features.order.dto.response.CheckoutResponse;
import com.trinhminhvi.techshop.features.order.dto.response.OrderDetailResponse;
import com.trinhminhvi.techshop.features.order.dto.response.OrderItemDetailResponse;
import com.trinhminhvi.techshop.features.order.dto.response.OrderSummaryForAdminResponse;
import com.trinhminhvi.techshop.features.order.dto.response.OrderSummaryResponse;
import com.trinhminhvi.techshop.features.order.dto.response.VariantAttributeResponse;
import com.trinhminhvi.techshop.features.order.entity.Order;
import com.trinhminhvi.techshop.features.order.entity.OrderItem;
import com.trinhminhvi.techshop.features.order.enums.OrderStatus;
import com.trinhminhvi.techshop.features.order.enums.PaymentMethod;
import com.trinhminhvi.techshop.features.order.enums.PaymentProvider;
import com.trinhminhvi.techshop.features.order.enums.PaymentStatus;
import com.trinhminhvi.techshop.features.order.mapper.OrderMapper;
import com.trinhminhvi.techshop.features.order.repository.OrderItemRepository;
import com.trinhminhvi.techshop.features.order.repository.OrderRepository;
import com.trinhminhvi.techshop.features.order.service.OrderService;
import com.trinhminhvi.techshop.features.payment.entity.Payment;
import com.trinhminhvi.techshop.features.payment.repository.PaymentRepository;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.entity.ProductVariant;
import com.trinhminhvi.techshop.features.product.entity.VariantAttribute;
import com.trinhminhvi.techshop.features.product.repository.ProductVariantRepository;
import com.trinhminhvi.techshop.features.user.entity.Address;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.AddressRepository;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    private static final ObjectMapper SNAPSHOT_MAPPER = new ObjectMapper();

    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final AddressRepository addressRepository;
    private final CouponRepository couponRepository;
    private final CouponUsageRepository couponUsageRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PaymentRepository paymentRepository;
    private final ProductVariantRepository productVariantRepository;

    private final OrderMapper orderMapper;

    // @PersistenceContext
    // private EntityManager entityManager;

    // Các hàm được helpper chức năng checkout

    // CÁC HÀM XỬ LÝ VẤN ĐỀ ĐỊA CHỈ KHI CHECKOUT

    // validate nghiệp vụ trước khi thao tác database.
    private void validateCheckoutRequest(CheckoutRequest request) {

        if (request.getUseSavedAddress()) {

            if (request.getAddressId() == null) {
                throw new BadRequestException(ErrorCode.ADDRESS_IS_REQUIRED);
            }

        } else {

            NewAddressRequest address = request.getNewAddress();

            if (address == null) {
                throw new BadRequestException(ErrorCode.NEW_ADDRESS_IS_REQUIRED);
            }

            if (address.getAddressLine() == null
                    || address.getAddressLine().isBlank()) {
                throw new BadRequestException(ErrorCode.ADDRESS_LINE_IS_REQUIRED);
            }

            if (address.getDistrict() == null
                    || address.getDistrict().isBlank()) {
                throw new BadRequestException(ErrorCode.DISTRICT_IS_REQUIRED);
            }

            if (address.getCity() == null
                    || address.getCity().isBlank()) {
                throw new BadRequestException(ErrorCode.CITY_IS_REQUIRED);
            }

            if (request.getSaveNewAddress() == null) {
                request.setSaveNewAddress(false);
            }
        }
    }

    // lấy address nếu đó là address đã có sẵn trong danh sách address của khách
    // hàng
    // mặc định các thông tin sẽ được lấy từ profile của user hiện tại
    private CheckoutAddress getSavedAddress(
            User user,
            CheckoutRequest request) {

        System.out.println("=====================================");
        System.out.println("Reciver Name is " + request.getReceiverName());
        System.out.println("Reciver Phone is " + request.getReceiverPhone());
        System.out.println("=====================================");

        System.out.println("=====================================");
        System.out.println("User Reciver Name is " + user.getFullName());
        System.out.println("User Reciver Phone is " + user.getPhone());
        System.out.println("=====================================");

        Address address = addressRepository
                .findByAddressIdAndUser(request.getAddressId(), user)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ADDRESS_NOT_FOUND));

        return CheckoutAddress.builder()
                .receiverName(
                        request.getReceiverName() == null || request.getReceiverName().isBlank()
                                ? user.getFullName()
                                : request.getReceiverName())
                .receiverPhone(
                        request.getReceiverPhone() == null || request.getReceiverPhone().isBlank()
                                ? user.getPhone()
                                : request.getReceiverPhone())
                .addressLine(address.getAddressLine())
                .district(address.getDistrict())
                .city(address.getCity())
                .build();
    }

    // lưu địa chỉ mới nếu khách hàng muốn lưu
    private void saveNewAddress(
            User user,
            NewAddressRequest request) {

        boolean hasAddress = addressRepository.existsByUser(user);

        boolean isDefault = request.isDefaultAddress();

        if (!hasAddress) {
            isDefault = true;
        }

        if (isDefault) {
            addressRepository.clearDefaultAddress(user);
        }

        Address address = Address.builder()
                .user(user)
                .addressLine(request.getAddressLine())
                .district(request.getDistrict())
                .city(request.getCity())
                .defaultAddress(isDefault)
                .build();

        addressRepository.save(address);
    }

    // lấy newAddress nếu khách hàng sử dụng địa chỉ mới
    // được lấy từ request của khách hàng trên tầng dto
    private CheckoutAddress getNewAddress(
            User user,
            CheckoutRequest request) {

        NewAddressRequest newAddress = request.getNewAddress();

        if (Boolean.TRUE.equals(request.getSaveNewAddress())) {
            saveNewAddress(user, newAddress);
        }

        return CheckoutAddress.builder()
                .receiverName(
                        request.getReceiverName() == null
                                || request.getReceiverName().isBlank()
                                        ? user.getFullName()
                                        : request.getReceiverName())
                .receiverPhone(
                        request.getReceiverPhone() == null
                                || request.getReceiverPhone().isBlank()
                                        ? user.getPhone()
                                        : request.getReceiverPhone())
                .addressLine(newAddress.getAddressLine())
                .district(newAddress.getDistrict())
                .city(newAddress.getCity())
                .build();
    }

    // xử lý vấn đề khách hàng sử dụng địa chỉ cũ hay mới.
    private CheckoutAddress getCheckoutAddress(
            User user,
            CheckoutRequest request) {

        if (request.getUseSavedAddress()) {
            return getSavedAddress(user, request);
        }

        return getNewAddress(user, request);
    }

    // CÁC HÀM XỬ LÝ CÁC VẤN ĐỀ VỀ CART KHI CHECKOUT

    // Lấy đúng các Item đã chọn từ cart và check xem cart đó có đúng của khách hàng
    // đó hay không
    private List<CartItem> getCheckoutCartItems(
            User user,
            CheckoutRequest request) {

        Integer cartId = cartRepository.findCartIdByUser(user)
                .orElseThrow(() -> new NotFoundException(ErrorCode.CART_NOT_FOUND));

        List<CartItem> cartItems = cartItemRepository.findCheckoutItems(
                cartId,
                request.getCartItemIds());

        if (cartItems.size() != request.getCartItemIds().size()) {
            throw new BadRequestException(ErrorCode.SOME_CART_ITEMS_DO_NOT_EXIST);
        }

        return cartItems;
    }

    private Map<Integer, ProductVariant> lockVariants(List<Integer> variantIds) {
        List<Integer> ids = variantIds.stream().distinct().sorted().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<ProductVariant> variants = productVariantRepository.findAllByIdForUpdate(ids);
        if (variants.size() != ids.size()) {
            throw new NotFoundException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND);
        }
        return variants.stream().collect(Collectors.toMap(ProductVariant::getVariantId, Function.identity()));
    }

    private void lockCheckoutVariants(List<CartItem> items) {
        Map<Integer, ProductVariant> variants = lockVariants(items.stream()
                .map(item -> item.getProductVariant().getVariantId()).toList());
        items.forEach(item -> item.setProductVariant(variants.get(item.getProductVariant().getVariantId())));
    }

    // Kiểm tra tồn kho trước khi tạo order
    private void validateStock(List<CartItem> cartItems) {

        for (CartItem cartItem : cartItems) {

            ProductVariant variant = cartItem.getProductVariant();

            if (!Boolean.TRUE.equals(variant.getIsActive())) {
                throw new ConflictException(ErrorCode.PRODUCT_VARIANT_IS_NO_LONGER_AVAILABLE);
            }
            if (variant.getStock() < cartItem.getQuantity()) {
                throw new ConflictException(ErrorCode.INSUFFICIENT_STOCK_DYNAMIC, variant.getProduct().getName() + " does not have enough stock.");
            }

        }

    }

    // Tính tổng tiền đã có discount và thể hiện thông qua PriceSumary
    private PriceSummary calculatePriceSummary(List<CartItem> cartItems) {

        BigDecimal totalPrice = BigDecimal.ZERO;
        int totalQuantity = 0;

        for (CartItem cartItem : cartItems) {

            BigDecimal itemTotal = Money.vnd(cartItem.getProductVariant().getPrice())
                    .multiply(BigDecimal.valueOf(cartItem.getQuantity()));

            totalPrice = totalPrice.add(itemTotal);

            totalQuantity += cartItem.getQuantity();
        }

        return PriceSummary.builder()
                .totalPrice(totalPrice)
                .discountAmount(BigDecimal.ZERO)
                .finalPrice(totalPrice)
                .totalQuantity(totalQuantity)
                .totalProduct(cartItems.size())
                .build();
    }

    // XỬ LÝ CÁC VẤN ĐỀ VỀ COUPON KHI CHECKOUT

    // Thực hiện các nhiệm vụ:
    // Không nhập coupon → trả về null
    // Coupon tồn tại
    // Coupon đang active
    // Chưa hết hạn
    // Đã đến ngày bắt đầu
    // Còn số lượng
    // Đơn hàng đủ điều kiện
    // User chưa sử dụng
    private Coupon validateCoupon(User user, CheckoutRequest request, PriceSummary priceSummary) {

        if (request.getCouponCode() == null || request.getCouponCode().isBlank()) {
            return null;
        }

        Coupon coupon = couponRepository.findByCodeForUpdate(CouponCodes.normalize(request.getCouponCode()))
                .orElseThrow(() -> new BadRequestException(ErrorCode.MA_GIAM_GIA_KHONG_TON_TAI));

        if (!coupon.getActive()) {
            throw new BadRequestException(ErrorCode.MA_GIAM_GIA_KHONG_TON_TAI);
        }

        LocalDateTime now = LocalDateTime.now();

        if (coupon.getStartDate() != null && now.isBefore(coupon.getStartDate())) {
            throw new BadRequestException(ErrorCode.MA_GIAM_GIA_KHONG_TON_TAI);
        }

        if (coupon.getExpireDate() != null && now.isAfter(coupon.getExpireDate())) {
            throw new BadRequestException(ErrorCode.MA_GIAM_GIA_A_HET_HAN);
        }

        if (coupon.getQuantity() <= 0) {
            throw new BadRequestException(ErrorCode.COUPON_A_HET_SO_LAN_SU_DUNG);
        }

        if (priceSummary.getTotalPrice().compareTo(coupon.getMinimumOrder()) < 0) {
            throw new BadRequestException(
                    ErrorCode.COUPON_MINIMUM_ORDER_NOT_MET,
                    "Đơn hàng nhỏ nhất để áp dụng mã giảm giá là " + coupon.getMinimumOrder());
        }

        boolean used = couponUsageRepository.findUsageForUpdate(user, coupon).isPresent();

        if (used) {
            throw new BadRequestException(ErrorCode.BAN_A_SU_DUNG_MA_GIAM_GIA);
        }

        return coupon;
    }

    // Tính số tiền được giảm.
    private BigDecimal calculateDiscount(Coupon coupon, BigDecimal totalPrice) {

        if (coupon == null) {
            return BigDecimal.ZERO;
        }

        BigDecimal discount;

        if (coupon.getDiscountType() == DiscountType.PERCENT) {

            discount = totalPrice
                    .multiply(coupon.getDiscount())
                    .divide(BigDecimal.valueOf(100));

        } else {

            discount = coupon.getDiscount();

        }

        if (coupon.getMaximumDiscount() != null
                && discount.compareTo(coupon.getMaximumDiscount()) > 0) {

            discount = coupon.getMaximumDiscount();

        }

        return Money.vnd(discount).min(totalPrice);
    }

    // Cập nhật PriceSumary
    private void applyCoupon(
            PriceSummary priceSummary,
            BigDecimal discountAmount) {

        priceSummary.setDiscountAmount(discountAmount);

        priceSummary.setFinalPrice(
                priceSummary.getTotalPrice()
                        .subtract(discountAmount));
    }

    // CÁC HÀM XỬ LÝ VIỆC TẠO ORDER VÀ LIÊN QUAN ĐẾN ORDER

    // Tạo order
    private Order createOrder(
            User user,
            CheckoutAddress checkoutAddress,
            CheckoutRequest request,
            PriceSummary priceSummary,
            Coupon coupon) {

        Order order = Order.builder()
                .user(user)
                .coupon(coupon)
                .receiverName(checkoutAddress.getReceiverName())
                .receiverPhone(checkoutAddress.getReceiverPhone())
                .receiverAddress(checkoutAddress.getAddressLine())
                .receiverDistrict(checkoutAddress.getDistrict())
                .receiverCity(checkoutAddress.getCity())
                .note(request.getNote())
                .paymentMethod(request.getPaymentMethod())
                .totalPrice(priceSummary.getTotalPrice())
                .discountAmount(priceSummary.getDiscountAmount())
                .finalPrice(priceSummary.getFinalPrice())
                .status(OrderStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        return orderRepository.save(order);
    }

    // Tạo danh sách orderitems
    private void createOrderItems(
            Order order,
            List<CartItem> cartItems) {

        List<OrderItem> orderItems = new ArrayList<>();

        for (CartItem cartItem : cartItems) {

            OrderItem orderItem = OrderItem.builder()
                    .order(order)
                    .productVariant(cartItem.getProductVariant())
                    .price(Money.vnd(cartItem.getProductVariant().getPrice()))
                    .productNameSnapshot(cartItem.getProductVariant().getProduct().getName())
                    .skuSnapshot(cartItem.getProductVariant().getSku())
                    .attributesSnapshot(serializeAttributes(cartItem.getProductVariant().getVariantAttributes()))
                    .quantity(cartItem.getQuantity())
                    .build();

            orderItems.add(orderItem);
        }

        orderItemRepository.saveAll(orderItems);
    }

    private PaymentProvider getPaymentProvider(
            PaymentMethod paymentMethod) {

        return switch (paymentMethod) {

            case COD -> PaymentProvider.INTERNAL;

            case VNPAY -> PaymentProvider.VNPAY;

            case MOMO -> PaymentProvider.MOMO;
        };
    }

    // Tạo Payment
    private Payment createPayment(
            Order order,
            CheckoutRequest request,
            PriceSummary priceSummary) {

        Payment payment = Payment.builder()
                .order(order)
                .method(request.getPaymentMethod())
                .provider(getPaymentProvider(request.getPaymentMethod()))
                .amount(priceSummary.getFinalPrice())
                .status(priceSummary.getFinalPrice().signum() == 0 ? PaymentStatus.SUCCESS : PaymentStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        return paymentRepository.save(payment);
    }

    // Cập nhật lại tồn kho
    private void updateStock(List<CartItem> cartItems) {

        for (CartItem cartItem : cartItems) {

            ProductVariant variant = cartItem.getProductVariant();

            variant.setStock(
                    variant.getStock() - cartItem.getQuantity());

        }

        productVariantRepository.saveAll(
                cartItems.stream()
                        .map(CartItem::getProductVariant)
                        .toList());
    }

    // Lưu lại coupon đã xử dụng và cập nhật số lượng coupon
    private void saveCouponUsage(
            User user,
            Coupon coupon,
            Order order,
            BigDecimal discountAmount) {

        if (coupon == null) {
            return;
        }

        CouponUsage usage = CouponUsage.builder()
                .user(user)
                .coupon(coupon)
                .order(order)
                .discountAmount(discountAmount)
                .usedAt(LocalDateTime.now())
                .build();

        couponUsageRepository.save(usage);

        coupon.setQuantity(coupon.getQuantity() - 1);

        couponRepository.save(coupon);
    }

    // Xóa các sản phẩm đã checkout
    private void removeCartItems(List<CartItem> cartItems) {

        List<Integer> ids = cartItems.stream()
                .map(CartItem::getCartItemId)
                .toList();

        int deleted = cartItemRepository.deleteAllNative(ids);

        if (deleted != ids.size()) {
            throw new InternalServerException(ErrorCode.DELETE_CART_ITEMS_FAILED);
        }
    }

    // private void removeCartItems(List<CartItem> cartItems) {

    // Integer id = cartItems.get(0).getCartItemId();

    // System.out.println("Delete id = " + id);

    // System.out.println("Exists before = " + cartItemRepository.existsById(id));

    // cartItemRepository.deleteById(id);

    // cartItemRepository.flush();

    // System.out.println("Exists after = " + cartItemRepository.existsById(id));
    // }

    private CheckoutResponse buildCheckoutResponse(
            Order order,
            Payment payment) {

        return CheckoutResponse.builder()
                .orderId(order.getOrderId())
                .paymentMethod(payment.getMethod())
                .paymentStatus(payment.getStatus())
                .orderStatus(order.getStatus())
                .totalPrice(order.getTotalPrice())
                .discountAmount(order.getDiscountAmount())
                .finalPrice(order.getFinalPrice())
                .paymentUrl(payment.getPaymentUrl())
                .createdAt(order.getCreatedAt())
                .build();
    }

    // HELPER CHO CHỨC NĂNG GET ORDER
    private Page<Order> getOrderPage(
            User user,
            GetMyOrdersRequest request) {

        Pageable pageable = PageRequest.of(
                request.getPageNum() - 1,
                request.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));

        if (request.getStatus() == null) {
            return orderRepository.findByUserOrderByCreatedAtDesc(
                    user,
                    pageable);
        }

        return orderRepository.findByUserAndStatusOrderByCreatedAtDesc(
                user,
                request.getStatus(),
                pageable);
    }

    private List<Order> loadOrderDetails(Page<Order> orderPage) {

        if (orderPage.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> orderIds = orderPage.getContent()
                .stream()
                .map(Order::getOrderId)
                .toList();

        return orderRepository.findByOrderIdIn(orderIds);
    }

    private OrderSummaryResponse mapOrderSummary(Order order) {

        OrderItem firstOrderItem = order.getOrderItems().get(0);

        Product product = firstOrderItem.getProductVariant().getProduct();

        String thumbnail = product.getProductImages()
                .stream()
                .filter(ProductImage::isThumbnail)
                .findFirst()
                .map(ProductImage::getImagePath)
                .orElse(null);

        String productName = firstOrderItem.getProductNameSnapshot() == null
                ? product.getName() : firstOrderItem.getProductNameSnapshot();

        if (order.getOrderItems().size() > 1) {
            productName += " (+" + (order.getOrderItems().size() - 1) + ")";
        }

        return OrderSummaryResponse.builder()
                .orderId(order.getOrderId())
                .thumbnail(thumbnail)
                .productName(productName)
                .totalProduct(order.getOrderItems().size())
                .finalPrice(order.getFinalPrice())
                .paymentMethod(order.getPayment().getMethod())
                .paymentStatus(order.getPayment().getStatus())
                .orderStatus(order.getStatus())
                .createdAt(order.getCreatedAt())
                .build();
    }

    private PageableResponse<List<OrderSummaryResponse>> buildPageableResponse(
            Page<Order> orderPage,
            List<OrderSummaryResponse> responses) {

        return PageableResponse.<List<OrderSummaryResponse>>builder()
                .pageNum(orderPage.getNumber() + 1)
                .pageSize(orderPage.getSize())
                .totalElements(orderPage.getTotalElements())
                .totalPages(orderPage.getTotalPages())
                .items(responses)
                .build();
    }

    // HELPER cho hàm lấy chi tiết order

    private List<VariantAttributeResponse> mapVariantAttributes(
            List<VariantAttribute> variantAttributes) {

        if (variantAttributes == null) {
            return List.of();
        }
        return variantAttributes.stream()

                .map(attribute -> VariantAttributeResponse.builder()

                        .attributeName(
                                attribute.getAttrValue()
                                        .getAttribute()
                                        .getName())

                        .value(
                                attribute.getAttrValue()
                                        .getValue())

                        .build())

                .toList();
    }

    private String serializeAttributes(List<VariantAttribute> attributes) {
        try {
            return SNAPSHOT_MAPPER.writeValueAsString(mapVariantAttributes(attributes));
        } catch (JsonProcessingException ex) {
            throw new InternalServerException(ErrorCode.CANNOT_SAVE_ORDER_ATTRIBUTES, ex);
        }
    }

    private List<VariantAttributeResponse> readAttributes(OrderItem item, ProductVariant variant) {
        if (item.getAttributesSnapshot() == null) {
            return mapVariantAttributes(variant.getVariantAttributes());
        }
        try {
            return SNAPSHOT_MAPPER.readValue(item.getAttributesSnapshot(),
                    new TypeReference<List<VariantAttributeResponse>>() {});
        } catch (JsonProcessingException ex) {
            throw new InternalServerException(ErrorCode.CANNOT_READ_ORDER_ATTRIBUTES, ex);
        }
    }

    private OrderItemDetailResponse mapOrderItem(
            OrderItem orderItem) {

        ProductVariant variant = orderItem.getProductVariant();

        Product product = variant.getProduct();

        return OrderItemDetailResponse.builder()

                .productId(product.getProductId())

                .productName(orderItem.getProductNameSnapshot() == null
                        ? product.getName() : orderItem.getProductNameSnapshot())

                .thumbnail(product.getThumbnailPath())

                .sku(orderItem.getSkuSnapshot() == null ? variant.getSku() : orderItem.getSkuSnapshot())

                .price(orderItem.getPrice())

                .quantity(orderItem.getQuantity())

                .attributes(readAttributes(orderItem, variant))

                .build();
    }

    private OrderDetailResponse buildOrderDetailResponse(
            Order order) {

        Payment payment = order.getPayment();

        PaymentProvider provider = payment == null ? null : payment.getProvider();

        PaymentStatus status = payment == null ? null : payment.getStatus();

        return OrderDetailResponse.builder()
                .orderId(order.getOrderId())

                .receiverName(order.getReceiverName())
                .receiverPhone(order.getReceiverPhone())

                .receiverAddress(order.getReceiverAddress())
                .receiverDistrict(order.getReceiverDistrict())
                .receiverCity(order.getReceiverCity())

                .note(order.getNote())

                .paymentMethod(order.getPaymentMethod())
                .paymentProvider(provider)
                .paymentStatus(status)

                .orderStatus(order.getStatus())

                .totalPrice(order.getTotalPrice())
                .discountAmount(order.getDiscountAmount())
                .finalPrice(order.getFinalPrice())

                .couponCode(
                        order.getCoupon() == null
                                ? null
                                : order.getCoupon().getCode())

                .createdAt(order.getCreatedAt())

                .items(
                        order.getOrderItems()
                                .stream()
                                .map(this::mapOrderItem)
                                .toList())

                .build();
    }

    private void loadOrderItemAttributes(Order order) {
        List<Integer> variantIds = order.getOrderItems().stream()
                .map(item -> item.getProductVariant().getVariantId())
                .distinct()
                .toList();
        if (!variantIds.isEmpty()) {
            productVariantRepository.findAllByIdWithAttributes(variantIds);
        }
    }

    // HEPPER DÀNH CHO CHỨC NĂNG CANCELLED

    private void validateCancelable(Order order) {

        if (order.getStatus() != OrderStatus.PENDING
                && order.getStatus() != OrderStatus.CONFIRMED
                && order.getStatus() != OrderStatus.PROCESSING) {
            throw new ConflictException(ErrorCode.ONLY_ORDERS_BEFORE_SHIPPING_CAN_BE_CANCELLED);
        }
    }

    private void cancelOrderStatus(Order order) {

        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());

        orderRepository.save(order);
    }

    private void cancelPayment(Order order) {

        Payment payment = order.getPayment();

        if (payment == null) {
            return;
        }

        switch (payment.getMethod()) {

            case COD -> payment.setStatus(
                    PaymentStatus.CANCELLED);

            case VNPAY, MOMO -> {
                if (payment.getAmount() != null && payment.getAmount().signum() == 0) {
                    payment.setStatus(PaymentStatus.CANCELLED);
                } else if (payment.getStatus() == PaymentStatus.SUCCESS) {
                    payment.setStatus(PaymentStatus.REFUND_PENDING);
                } else {
                    payment.setStatus(PaymentStatus.PENDING);
                }
            }
        }

        paymentRepository.save(payment);
    }

    private void restoreStock(Order order) {

        Map<Integer, ProductVariant> variants = lockVariants(order.getOrderItems().stream()
                .map(item -> item.getProductVariant().getVariantId()).toList());

        for (OrderItem orderItem : order.getOrderItems()) {

            ProductVariant variant = variants.get(orderItem.getProductVariant().getVariantId());

            variant.setStock(
                    variant.getStock() + orderItem.getQuantity());

        }

        productVariantRepository.saveAll(List.copyOf(variants.values()));
    }

    private void restoreCoupon(User user, Order order) {

        Coupon coupon = order.getCoupon();

        if (coupon == null) {
            return;
        }

        coupon = couponRepository.findByIdForUpdate(coupon.getCouponId())
                .orElseThrow(() -> new NotFoundException(ErrorCode.COUPON_NOT_FOUND));
        if (couponUsageRepository.deleteByOrder(order) == 0) {
            return;
        }

        coupon.setQuantity(
                coupon.getQuantity() + 1);

        couponRepository.save(coupon);
    }

    // Helper dành cho việc cập nhật trạng thái của admin

    private void validateAdminCancelable(Order order) {
        validateCancelable(order);
    }

    private void validateNextStatus(OrderStatus current, OrderStatus next) {
        OrderStatus expected = switch (current) {
            case PENDING -> OrderStatus.CONFIRMED;
            case CONFIRMED -> OrderStatus.PROCESSING;
            case PROCESSING -> OrderStatus.SHIPPING;
            case SHIPPING -> OrderStatus.DELIVERED;
            case DELIVERED -> OrderStatus.COMPLETED;
            case COMPLETED, CANCELLED -> null;
        };
        if (next == null || next != expected) {
            throw new ConflictException(ErrorCode.INVALID_ORDER_STATUS_TRANSITION);
        }
    }

    // Hàm chức năng

    @Override
    @Transactional(readOnly = true)
    public PageableResponse<List<OrderSummaryResponse>> getMyOrders(
            String userId,
            GetMyOrdersRequest request) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

        Page<Order> orderPage = getOrderPage(user, request);

        List<Order> orders = loadOrderDetails(orderPage);

        Map<String, Order> orderMap = orders.stream()
                .collect(Collectors.toMap(
                        Order::getOrderId,
                        Function.identity()));

        List<OrderSummaryResponse> responses = orderPage.getContent()
                .stream()
                .map(order -> mapOrderSummary(orderMap.get(order.getOrderId())))
                .toList();

        return buildPageableResponse(orderPage, responses);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDetailResponse getMyOrderDetail(String userId, String orderId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

        Order order = orderRepository.findOrderDetail(orderId, user)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORDER_NOT_FOUND));

        loadOrderItemAttributes(order);
        return buildOrderDetailResponse(order);
    }

    // CHECKOUT

    @Override
    @Transactional
    public CheckoutResponse checkout(String userId, CheckoutRequest request) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

        validateCheckoutRequest(request);

        CheckoutAddress checkoutAddress = getCheckoutAddress(user, request);

        // System.out.println("==============================");
        // System.out.println("Address đã tạo trong checkout");

        // System.out.println(checkoutAddress.getReceiverName());
        // System.out.println(checkoutAddress.getReceiverPhone());

        List<CartItem> cartItems = getCheckoutCartItems(user, request);

        lockCheckoutVariants(cartItems);
        validateStock(cartItems);

        PriceSummary priceSummary = calculatePriceSummary(cartItems);

        Coupon coupon = validateCoupon(user, request, priceSummary);

        BigDecimal discount = calculateDiscount(
                coupon,
                priceSummary.getTotalPrice());

        applyCoupon(priceSummary, discount);

        Order order = createOrder(
                user,
                checkoutAddress,
                request,
                priceSummary,
                coupon);

        createOrderItems(order, cartItems);

        Payment payment = createPayment(
                order,
                request,
                priceSummary);

        updateStock(cartItems);

        saveCouponUsage(user, coupon, order, discount);

        removeCartItems(cartItems);

        return buildCheckoutResponse(order, payment);
    }

    @Override
    @Transactional
    public void cancelOrder(String userId, String orderId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

        Order order = orderRepository.findByIdAndUserForUpdate(orderId, user)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORDER_NOT_FOUND));

        validateCancelable(order);

        cancelOrderStatus(order);

        cancelPayment(order);

        restoreStock(order);

        restoreCoupon(user, order);
    }

    @Override
    @Transactional(readOnly = true)
    public PageableResponse<List<OrderSummaryForAdminResponse>> getAllOrdersForAdmin(GetOrdersRequest request) {

        Sort sort = "DESC".equalsIgnoreCase(request.getSortDir())
                ? Sort.by(request.getSortBy()).descending()
                : Sort.by(request.getSortBy()).ascending();

        Pageable pageable = PageRequest.of(
                request.getPageNum() - 1,
                request.getPageSize(),
                sort);

        String search = (request.getSearch() != null && !request.getSearch().trim().isEmpty())
                ? request.getSearch().trim()
                : null;

        Page<OrderSummaryForAdminResponse> orderPage = orderRepository.findSummariesForAdmin(
                request.getStatus(), search, pageable);
        List<OrderSummaryForAdminResponse> items = orderPage.getContent();

        return PageableResponse.<List<OrderSummaryForAdminResponse>>builder()
                .pageNum(request.getPageNum())
                .pageSize(request.getPageSize())
                .totalElements(orderPage.getTotalElements())
                .totalPages(orderPage.getTotalPages())
                .items(items)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDetailResponse getOrderDetailForAdmin(String orderId) {

        Order order = orderRepository.findOrderDetailForAdmin(orderId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORDER_NOT_FOUND));

        loadOrderItemAttributes(order);
        return buildOrderDetailResponse(order);
    }

    @Override
    @Transactional
    public void updateOrderStatusForAdmin(String orderId, UpdateOrderStatusRequest request) {

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ORDER_NOT_FOUND));

        OrderStatus currentStatus = order.getStatus();
        OrderStatus newStatus = request.getStatus();

        if (currentStatus == newStatus) {
            return;
        }

        if (newStatus == OrderStatus.CANCELLED) {
            validateAdminCancelable(order);
            cancelOrderStatus(order);
            cancelPayment(order);
            restoreStock(order);
            restoreCoupon(order.getUser(), order);
            return;
        }

        validateNextStatus(currentStatus, newStatus);
        order.setStatus(newStatus);
        order.setUpdatedAt(LocalDateTime.now());
        orderRepository.save(order);
    }

}
