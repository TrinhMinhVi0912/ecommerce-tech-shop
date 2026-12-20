package com.trinhminhvi.techshop.features.brand.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.brand.dto.request.CreateBrandRequest;
import com.trinhminhvi.techshop.features.brand.dto.request.UpdateBrandRequest;
import com.trinhminhvi.techshop.features.brand.dto.response.BrandResponse;
import com.trinhminhvi.techshop.features.brand.service.BrandService;

class BrandControllerTest {
    private BrandService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(BrandService.class);
        mvc = MockMvcBuilders.standaloneSetup(
                new BrandController(service), new BrandAdminController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // GET /brands
    @Test
    void listUsesDefaultPagination() throws Exception {
        when(service.getAllBrands(any(), any())).thenReturn(
                PageableResponse.<List<BrandResponse>>builder()
                        .pageNum(1).pageSize(5).items(List.of()).totalElements(0L).totalPages(0).build());

        mvc.perform(get("/brands"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items").isArray());

        verify(service).getAllBrands(argThat(p -> p.getPageNumber() == 0 && p.getPageSize() == 5), any());
    }

    @ParameterizedTest
    @CsvSource({"2, 3, ASC", "4, 8, DESC"})
    void listPassesPaginationAndSort(int page, int size, String direction) throws Exception {
        when(service.getAllBrands(any(), any())).thenReturn(
                PageableResponse.<List<BrandResponse>>builder().items(List.of()).build());

        mvc.perform(get("/brands").param("pageNum", String.valueOf(page))
                .param("pageSize", String.valueOf(size)).param("sortDir", direction)
                .param("sortBy", "name").param("search", "test"))
                .andExpect(status().isOk());

        verify(service).getAllBrands(argThat(p -> p.getPageNumber() == page - 1
                && p.getPageSize() == size
                && p.getSort().getOrderFor("name") != null
                && p.getSort().getOrderFor("name").getDirection().name().equals(direction)),
                argThat(r -> "test".equals(r.getSearch())));
    }

    // GET /brands/{id}
    @ParameterizedTest
    @ValueSource(ints = {1, 9})
    void detailReturnsRequestedItem(int id) throws Exception {
        when(service.getBrandById(id)).thenReturn(BrandResponse.builder()
                .brandId(id).name("Example").build());

        mvc.perform(get("/brands/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.brandId").value(id))
                .andExpect(jsonPath("$.data.name").value("Example"));

        verify(service).getBrandById(id);
    }

    @Test
    void detailReturnsErrorWhenMissing() throws Exception {
        when(service.getBrandById(99)).thenThrow(new RuntimeException("Not found"));

        mvc.perform(get("/brands/{id}", 99))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Not found"));
    }

    // POST /admin/brands
    @Test
    void createReturnsCreatedItem() throws Exception {
        when(service.createBrand(any())).thenReturn(BrandResponse.builder()
                .brandId(2).name("Example").build());

        mvc.perform(post("/admin/brands").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Example\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.brandId").value(2));

        verify(service).createBrand(argThat(r -> "Example".equals(r.getName())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":\"  \"}"})
    void createRejectsMissingOrBlankName(String body) throws Exception {
        mvc.perform(post("/admin/brands").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }

    // PUT /admin/brands/{id}
    @Test
    void updateReturnsUpdatedItem() throws Exception {
        when(service.updateBrand(eq(3), any())).thenReturn(BrandResponse.builder()
                .brandId(3).name("Updated").build());

        mvc.perform(put("/admin/brands/{id}", 3).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Updated"));

        verify(service).updateBrand(eq(3), argThat(r -> "Updated".equals(r.getName())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":\"  \"}"})
    void updateRejectsMissingOrBlankName(String body) throws Exception {
        mvc.perform(put("/admin/brands/{id}", 3).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }

    // DELETE /admin/brands/{id}
    @ParameterizedTest
    @ValueSource(ints = {2, 7})
    void deleteDelegatesRequestedId(int id) throws Exception {
        mvc.perform(delete("/admin/brands/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(service).deleteBrand(id);
    }

    @Test
    void deleteReturnsErrorWhenServiceFails() throws Exception {
        doThrow(new RuntimeException("Cannot delete")).when(service).deleteBrand(99);

        mvc.perform(delete("/admin/brands/{id}", 99))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cannot delete"));
    }
}
