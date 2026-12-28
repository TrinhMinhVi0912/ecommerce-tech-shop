package com.trinhminhvi.techshop.features.product.controller;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.features.product.dto.request.GetProductsRequest;
import com.trinhminhvi.techshop.features.product.dto.response.CompareProductResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductDetailResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductResponse;
import com.trinhminhvi.techshop.features.product.dto.response.SearchSuggestionsResponse;
import com.trinhminhvi.techshop.features.product.search.ProductSearchService;
import com.trinhminhvi.techshop.features.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@RestController
@RequestMapping("/products")
@CrossOrigin("*")
@RequiredArgsConstructor
public class ProductUserController {

    private final ProductService productService;
    private final ProductSearchService productSearchService;

    // @RequestParam(required = false,defaultValue = "5") Integer pageSize,
    // @RequestParam(required = false,defaultValue = "1") Integer pageNum,
    // @RequestParam(required = false, defaultValue = "productId") String sortBy,
    // @RequestParam(required = false,defaultValue = "ASC") String sortDir,
    // @RequestParam(required = false) String search

    @GetMapping
    public ApiResponse<PageableResponse<List<ProductResponse>>> getAllProduct(GetProductsRequest getAllProductRequest) {
        Sort sort = null;
        if (getAllProductRequest.getSortDir().equalsIgnoreCase("ASC")) {
            sort = Sort.by(getAllProductRequest.getSortBy()).ascending();
        } else {
            sort = Sort.by(getAllProductRequest.getSortBy()).descending();
        }
        return ApiResponse.<PageableResponse<List<ProductResponse>>>builder()
                .success(true)
                .message("Get Products Successfully")
                .data(productService.getAllProductForCustomer(PageRequest.of(
                        getAllProductRequest.getPageNum() - 1,
                        getAllProductRequest.getPageSize(),
                        sort), getAllProductRequest))
                .build();
    }

    @GetMapping("/{id}")
    public ApiResponse<ProductDetailResponse> getProductById(@PathVariable Integer id) {
        return ApiResponse.<ProductDetailResponse>builder()
                .success(true)
                .message("Get Detail Product Successfully")
                .data(productService.getProductByIdForCustomer(id))
                .build();
    }

    @GetMapping("/compare")
    public ApiResponse<CompareProductResponse> compareProducts(
            @RequestParam(required = false) List<Integer> productIds,
            @RequestParam(required = false) Integer productId1,
            @RequestParam(required = false) Integer productId2) {

        CompareProductResponse response;
        if (productIds != null && !productIds.isEmpty()) {
            response = productService.compareProducts(productIds);
        } else {
            if (productId1 == null || productId2 == null) {
                throw new BadRequestException(ErrorCode.COMPARE_PRODUCT_COUNT_INVALID);
            }
            response = productService.compareProducts(productId1, productId2);
        }

        return ApiResponse.<CompareProductResponse>builder()
                .success(true)
                .message("Compare products successfully.")
                .data(response)
                .build();
    }

    @GetMapping("/search/suggestions")
    public ApiResponse<SearchSuggestionsResponse> getSearchSuggestions(
            @RequestParam(name = "q", required = false) String query) {
        return ApiResponse.success(
                productSearchService.getSuggestions(query),
                "Get search suggestions successfully.");
    }

    @GetMapping("/search/facets")
    public ApiResponse<Map<String, List<SearchSuggestionsResponse.FacetValue>>> getSearchFacets(
            @RequestParam(required = false) Integer categoryId) {
        return ApiResponse.success(
                productSearchService.getFacets(categoryId),
                "Get search facets successfully.");
    }

}
