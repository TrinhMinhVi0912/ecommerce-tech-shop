package com.trinhminhvi.techshop.features.wishlist.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;
import com.trinhminhvi.techshop.features.wishlist.dto.request.GetMyWishlistRequest;
import com.trinhminhvi.techshop.features.wishlist.entity.Wishlist;
import com.trinhminhvi.techshop.features.wishlist.repository.WishlistRepository;
import com.trinhminhvi.techshop.features.wishlist.service.impl.WishlistServiceImpl;

@ExtendWith(MockitoExtension.class)
class WishlistServiceTest {
    @Mock private UserRepository users;
    @Mock private ProductRepository products;
    @Mock private WishlistRepository wishlists;
    @InjectMocks private WishlistServiceImpl service;
    private User user;
    private Product product;

    @BeforeEach
    void setUp() {
        user = User.builder().userId("user-1").build();
        product = Product.builder().productId(2).name("Laptop").basePrice(BigDecimal.TEN)
                .productImages(List.of()).build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
    }

    @Test
    void addStoresProductAndUser() {
        when(products.findById(2)).thenReturn(Optional.of(product));
        service.addToWishlist("user-1", 2);
        verify(wishlists).save(argThat(w -> w.getUser() == user && w.getProduct() == product
                && "user-1".equals(w.getId().getUserId()) && w.getId().getProductId() == 2));
    }

    @Test
    void addRejectsDuplicate() {
        when(products.findById(2)).thenReturn(Optional.of(product));
        when(wishlists.existsByUserAndProduct(user, product)).thenReturn(true);
        var error = assertThrows(RuntimeException.class, () -> service.addToWishlist("user-1", 2));
        assertEquals("Product already exists in wishlist.", error.getMessage());
        verify(wishlists, never()).save(any());
    }

    @Test
    void addRejectsMissingProduct() {
        when(products.findById(2)).thenReturn(Optional.empty());
        var error = assertThrows(RuntimeException.class, () -> service.addToWishlist("user-1", 2));
        assertEquals("Product not found.", error.getMessage());
        verifyNoInteractions(wishlists);
    }

    @Test
    void removeExistingProduct() {
        when(products.findById(2)).thenReturn(Optional.of(product));
        when(wishlists.existsByUserAndProduct(user, product)).thenReturn(true);
        service.removeFromWishlist("user-1", 2);
        verify(wishlists).deleteByUserAndProduct(user, product);
    }

    @Test
    void removeAbsentProductIsReported() {
        when(products.findById(2)).thenReturn(Optional.of(product));
        var error = assertThrows(RuntimeException.class, () -> service.removeFromWishlist("user-1", 2));
        assertEquals("Product not found in wishlist.", error.getMessage());
        verify(wishlists, never()).deleteByUserAndProduct(any(), any());
    }

    @ParameterizedTest
    @CsvSource({"1, 10", "2, 3", "4, 1"})
    void listUsesRequestedPage(int page, int size) {
        var request = GetMyWishlistRequest.builder().pageNum(page).pageSize(size).build();
        var pageable = PageRequest.of(page - 1, size);
        var row = Wishlist.builder().user(user).product(product).build();
        int contentSize = Math.min(size, 5 - (page - 1) * size);
        when(wishlists.findByUser(user, pageable))
                .thenReturn(new PageImpl<>(Collections.nCopies(contentSize, row), pageable, 5));
        var result = service.getMyWishlist("user-1", request);
        assertEquals(page, result.getPageNum());
        assertEquals(size, result.getPageSize());
        assertEquals(5L, result.getTotalElements());
        assertEquals(2, result.getItems().get(0).getProductId());
        assertEquals(BigDecimal.TEN, result.getItems().get(0).getBasePrice());
        assertEquals("/images/products/default.jpg", result.getItems().get(0).getThumbnailImagePath());
    }

    @ParameterizedTest
    @CsvSource({"0, 10", "-1, 10", "1, 0", "1, -2"})
    void listRejectsInvalidPagination(int page, int size) {
        var request = GetMyWishlistRequest.builder().pageNum(page).pageSize(size).build();
        assertThrows(IllegalArgumentException.class, () -> service.getMyWishlist("user-1", request));
        verifyNoInteractions(wishlists);
    }
}
