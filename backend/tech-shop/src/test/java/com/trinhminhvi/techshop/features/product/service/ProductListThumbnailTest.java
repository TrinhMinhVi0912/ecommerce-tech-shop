package com.trinhminhvi.techshop.features.product.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.trinhminhvi.techshop.features.product.dto.request.GetProductsRequest;
import com.trinhminhvi.techshop.features.product.dto.response.ProductResponse;
import com.trinhminhvi.techshop.features.product.entity.Product;
import com.trinhminhvi.techshop.features.product.entity.ProductImage;
import com.trinhminhvi.techshop.features.product.mapper.ProductMapper;
import com.trinhminhvi.techshop.features.product.repository.ProductImageRepository;
import com.trinhminhvi.techshop.features.product.repository.ProductRepository;
import com.trinhminhvi.techshop.features.product.service.impl.ProductServiceImpl;

@ExtendWith(MockitoExtension.class)
class ProductListThumbnailTest {
    @Mock private ProductRepository products;
    @Mock private ProductImageRepository images;
    @Mock private ProductMapper mapper;
    @InjectMocks private ProductServiceImpl service;

    @Test
    void loadsThumbnailsForTheWholePageAndUsesDefaultWhenMissing() {
        var first = Product.builder().productId(1).build();
        var second = Product.builder().productId(2).build();
        var page = PageRequest.of(0, 10);
        var request = GetProductsRequest.builder().build();
        when(products.searchProduct(null, request.getMinPrice(), request.getMaxPrice(), null, (Set<Integer>) null, true, page))
                .thenReturn(new PageImpl<>(List.of(first, second), page, 2));
        when(images.findThumbnailsByProductIds(List.of(1, 2))).thenReturn(List.of(
                ProductImage.builder().product(first).imagePath("/first.jpg").isThumbnail(true).build()));
        when(mapper.toProductResponse(first)).thenReturn(ProductResponse.builder().build());
        when(mapper.toProductResponse(second)).thenReturn(ProductResponse.builder().build());
        var result = service.getAllProductForCustomer(page, request);
        assertEquals("/first.jpg", result.getItems().get(0).getThumbnailImagePath());
        assertEquals("/images/products/default.jpg", result.getItems().get(1).getThumbnailImagePath());
        verify(images).findThumbnailsByProductIds(List.of(1, 2));
    }
}
