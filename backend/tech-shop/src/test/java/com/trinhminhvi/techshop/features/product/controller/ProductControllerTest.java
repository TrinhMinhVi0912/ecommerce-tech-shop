package com.trinhminhvi.techshop.features.product.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.product.dto.response.CompareItemResponse;
import com.trinhminhvi.techshop.features.product.dto.response.CompareProductResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductDetailForAdminResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductDetailResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductForAdminResponse;
import com.trinhminhvi.techshop.features.product.dto.response.ProductResponse;
import com.trinhminhvi.techshop.features.product.search.ProductSearchService;
import com.trinhminhvi.techshop.features.product.service.ProductService;

class ProductControllerTest {
    private static ValidatorFactory validatorFactory;

    @BeforeAll
    static void openValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }
    private ProductService service;
    private ProductSearchService searchService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(ProductService.class);
        searchService = mock(ProductSearchService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ProductUserController(service, searchService),
                new ProductAdminController(service, new ObjectMapper(), validatorFactory.getValidator()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    // GET /products
    @Test
    void customerListUsesDefaults() throws Exception {
        when(service.getAllProductForCustomer(any(), any())).thenReturn(
                PageableResponse.<List<ProductResponse>>builder().items(List.of()).build());
        mvc.perform(get("/products")).andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isArray());
        verify(service).getAllProductForCustomer(argThat(p -> p.getPageNumber() == 0 && p.getPageSize() == 5), any());
    }

    @Test
    void customerListPassesFilters() throws Exception {
        when(service.getAllProductForCustomer(any(), any())).thenReturn(
                PageableResponse.<List<ProductResponse>>builder().items(List.of(ProductResponse.builder().productId(4).build())).build());
        mvc.perform(get("/products").param("pageNum", "2").param("pageSize", "3")
                .param("sortBy", "name").param("sortDir", "DESC").param("brandId", "7").param("search", "laptop"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].productId").value(4));
        verify(service).getAllProductForCustomer(argThat(p -> p.getPageNumber() == 1 && p.getPageSize() == 3
                && p.getSort().getOrderFor("name").isDescending()),
                argThat(r -> Integer.valueOf(7).equals(r.getBrandId()) && "laptop".equals(r.getSearch())));
    }

    @Test
    void customerListPropagatesServiceError() throws Exception {
        when(service.getAllProductForCustomer(any(), any())).thenThrow(new RuntimeException("List unavailable"));
        mvc.perform(get("/products")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("List unavailable"));
    }

    // GET /products/{id}
    @ParameterizedTest
    @ValueSource(ints = {1, 8})
    void customerDetailReturnsRequestedProduct(int id) throws Exception {
        when(service.getProductByIdForCustomer(id)).thenReturn(ProductDetailResponse.builder().productId(id).build());
        mvc.perform(get("/products/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.productId").value(id));
        verify(service).getProductByIdForCustomer(id);
    }

    @Test
    void customerDetailReturnsMissingError() throws Exception {
        when(service.getProductByIdForCustomer(99)).thenThrow(new RuntimeException("Product not found"));
        mvc.perform(get("/products/99")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Product not found"));
    }

    // GET /products/compare
    @Test
    void compareReturnsBothProducts() throws Exception {
        when(service.compareProducts(1, 2)).thenReturn(CompareProductResponse.builder().products(List.of(
                CompareItemResponse.builder().productId(1).build(),
                CompareItemResponse.builder().productId(2).build())).build());
        mvc.perform(get("/products/compare").param("productId1", "1").param("productId2", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.products.length()").value(2));
        verify(service).compareProducts(1, 2);
    }

    @Test
    void compareRequiresSecondId() throws Exception {
        mvc.perform(get("/products/compare").param("productId1", "1"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void compareReturnsServiceError() throws Exception {
        when(service.compareProducts(1, 99)).thenThrow(new RuntimeException("Product not found"));
        mvc.perform(get("/products/compare").param("productId1", "1").param("productId2", "99"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Product not found"));
    }

    // GET /admin/products
    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void adminListPassesPage(int page) throws Exception {
        when(service.getAllProductsForAdmin(any(), any())).thenReturn(
                PageableResponse.<List<ProductForAdminResponse>>builder().items(List.of()).build());
        mvc.perform(get("/admin/products").param("pageNum", String.valueOf(page)).param("isActive", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isArray());
        verify(service).getAllProductsForAdmin(argThat(p -> p.getPageNumber() == page - 1),
                argThat(r -> Boolean.FALSE.equals(r.getIsActive())));
    }

    @Test
    void adminListReturnsServiceError() throws Exception {
        when(service.getAllProductsForAdmin(any(), any())).thenThrow(new RuntimeException("List unavailable"));
        mvc.perform(get("/admin/products")).andExpect(status().isBadRequest());
    }

    // GET /admin/products/{id}
    @ParameterizedTest
    @ValueSource(ints = {2, 7})
    void adminDetailReturnsProduct(int id) throws Exception {
        when(service.getProductByIdForAdmin(id)).thenReturn(ProductDetailForAdminResponse.builder().isActive(true).build());
        mvc.perform(get("/admin/products/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(true));
        verify(service).getProductByIdForAdmin(id);
    }

    @Test
    void adminDetailReturnsMissingError() throws Exception {
        when(service.getProductByIdForAdmin(99)).thenThrow(new RuntimeException("Product not found"));
        mvc.perform(get("/admin/products/99")).andExpect(status().isBadRequest());
    }

    private MockMultipartFile productPart(String json) {
        return new MockMultipartFile("product", "", MediaType.TEXT_PLAIN_VALUE, json.getBytes(StandardCharsets.UTF_8));
    }

    private String validProduct(String name, boolean update) {
        return """
                {"name":"%s","description":"Example","basePrice":100,"brandId":1,"categoryId":2,
                 "%s":%s,"variants":[{"price":100,"stock":2,
                 "attributes":[{"attributeName":"RAM","attributeValue":"16GB"}]}]}
                """.formatted(name, update ? "thumbnail" : "thumbnailIndex", update ? "\"new_0\"" : "0");
    }

    // POST /admin/products
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void createPassesProductAndOptionalImage(boolean withImage) throws Exception {
        when(service.createProduct(any(), any())).thenReturn(ProductDetailForAdminResponse.builder().isActive(true).build());
        var request = multipart("/admin/products").file(productPart(validProduct("Laptop", false)));
        if (withImage) {
            request.file(new MockMultipartFile("images", "sample.png", "image/png", new byte[] {1, 2}));
        }
        mvc.perform(request).andExpect(status().isOk()).andExpect(jsonPath("$.data.isActive").value(true));
        verify(service).createProduct(argThat(r -> "Laptop".equals(r.getName())),
                argThat(images -> withImage ? images != null && images.size() == 1 : images == null || images.isEmpty()));
    }

    @Test
    void createReturnsServiceError() throws Exception {
        when(service.createProduct(any(), any())).thenThrow(new RuntimeException("Cannot create"));
        mvc.perform(multipart("/admin/products").file(productPart(validProduct("Laptop", false))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Cannot create"));
    }

    // PUT /admin/products/{id}
    @ParameterizedTest
    @ValueSource(strings = {"Laptop", "Updated laptop"})
    void updatePassesProductAndId(String name) throws Exception {
        when(service.updateProduct(eq(3), any(), any())).thenReturn(ProductDetailForAdminResponse.builder().isActive(true).build());
        mvc.perform(multipart(HttpMethod.PUT, "/admin/products/{id}", 3)
                .file(productPart(validProduct(name, true))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        verify(service).updateProduct(eq(3), argThat(r -> name.equals(r.getName())), any());
    }

    @Test
    void updateReturnsServiceError() throws Exception {
        when(service.updateProduct(eq(99), any(), any())).thenThrow(new RuntimeException("Product not found"));
        mvc.perform(multipart(HttpMethod.PUT, "/admin/products/{id}", 99).file(productPart(validProduct("Laptop", true))))
                .andExpect(status().isBadRequest());
    }

    // PATCH /admin/products/{id}/status
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void updateStatusPassesValue(boolean active) throws Exception {
        when(service.updateProductStatus(eq(3), any())).thenReturn(ProductDetailForAdminResponse.builder().isActive(active).build());
        mvc.perform(patch("/admin/products/3/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"isActive\":" + active + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.isActive").value(active));
        verify(service).updateProductStatus(eq(3), argThat(r -> Boolean.valueOf(active).equals(r.getIsActive())));
    }

    @Test
    void updateStatusRequiresValue() throws Exception {
        mvc.perform(patch("/admin/products/3/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }
}
