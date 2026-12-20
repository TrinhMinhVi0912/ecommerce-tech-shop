package com.trinhminhvi.techshop.features.category.controller;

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
import com.trinhminhvi.techshop.features.category.dto.request.CreateCategoryRequest;
import com.trinhminhvi.techshop.features.category.dto.request.UpdateCategoryRequest;
import com.trinhminhvi.techshop.features.category.dto.response.CategoryResponse;
import com.trinhminhvi.techshop.features.category.service.CategoryService;

class CategoryControllerTest {
    private CategoryService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(CategoryService.class);
        mvc = MockMvcBuilders.standaloneSetup(
                new CategoryController(service), new CategoryAdminController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // GET /categories
    @Test
    void listUsesDefaultPagination() throws Exception {
        when(service.getAllCategories(any(), any())).thenReturn(
                PageableResponse.<List<CategoryResponse>>builder()
                        .pageNum(1).pageSize(5).items(List.of()).totalElements(0L).totalPages(0).build());

        mvc.perform(get("/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items").isArray());

        verify(service).getAllCategories(argThat(p -> p.getPageNumber() == 0 && p.getPageSize() == 5), any());
    }

    @ParameterizedTest
    @CsvSource({"2, 3, ASC", "4, 8, DESC"})
    void listPassesPaginationAndSort(int page, int size, String direction) throws Exception {
        when(service.getAllCategories(any(), any())).thenReturn(
                PageableResponse.<List<CategoryResponse>>builder().items(List.of()).build());

        mvc.perform(get("/categories").param("pageNum", String.valueOf(page))
                .param("pageSize", String.valueOf(size)).param("sortDir", direction)
                .param("sortBy", "name").param("search", "test"))
                .andExpect(status().isOk());

        verify(service).getAllCategories(argThat(p -> p.getPageNumber() == page - 1
                && p.getPageSize() == size
                && p.getSort().getOrderFor("name") != null
                && p.getSort().getOrderFor("name").getDirection().name().equals(direction)),
                argThat(r -> "test".equals(r.getSearch())));
    }

    // GET /categories/{id}
    @ParameterizedTest
    @ValueSource(ints = {1, 9})
    void detailReturnsRequestedItem(int id) throws Exception {
        when(service.getCategoryById(id)).thenReturn(CategoryResponse.builder()
                .categoryId(id).name("Example").build());

        mvc.perform(get("/categories/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categoryId").value(id))
                .andExpect(jsonPath("$.data.name").value("Example"));

        verify(service).getCategoryById(id);
    }

    @Test
    void detailReturnsErrorWhenMissing() throws Exception {
        when(service.getCategoryById(99)).thenThrow(new RuntimeException("Not found"));

        mvc.perform(get("/categories/{id}", 99))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Not found"));
    }

    // POST /admin/categories
    @Test
    void createReturnsCreatedItem() throws Exception {
        when(service.createCategory(any())).thenReturn(CategoryResponse.builder()
                .categoryId(2).name("Example").build());

        mvc.perform(post("/admin/categories").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Example\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categoryId").value(2));

        verify(service).createCategory(argThat(r -> "Example".equals(r.getName())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":\"  \"}"})
    void createRejectsMissingOrBlankName(String body) throws Exception {
        mvc.perform(post("/admin/categories").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }

    // PUT /admin/categories/{id}
    @Test
    void updateReturnsUpdatedItem() throws Exception {
        when(service.updateCategory(eq(3), any())).thenReturn(CategoryResponse.builder()
                .categoryId(3).name("Updated").build());

        mvc.perform(put("/admin/categories/{id}", 3).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Updated"));

        verify(service).updateCategory(eq(3), argThat(r -> "Updated".equals(r.getName())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":\"  \"}"})
    void updateRejectsMissingOrBlankName(String body) throws Exception {
        mvc.perform(put("/admin/categories/{id}", 3).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }

    // DELETE /admin/categories/{id}
    @ParameterizedTest
    @ValueSource(ints = {2, 7})
    void deleteDelegatesRequestedId(int id) throws Exception {
        mvc.perform(delete("/admin/categories/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(service).deleteCategory(id);
    }

    @Test
    void deleteReturnsErrorWhenServiceFails() throws Exception {
        doThrow(new RuntimeException("Cannot delete")).when(service).deleteCategory(99);

        mvc.perform(delete("/admin/categories/{id}", 99))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cannot delete"));
    }
}
