package com.trinhminhvi.techshop.features.user.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.user.dto.response.UserForAdminResponse;
import com.trinhminhvi.techshop.features.user.service.UserService;

class ManageUserListControllerTest {
    private UserService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(UserService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ManageUserController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    // GET /admin/users
    @Test
    void listUsesDefaultPagination() throws Exception {
        when(service.getAllUsers(any(), any())).thenReturn(
                PageableResponse.<List<UserForAdminResponse>>builder().items(List.of()).build());
        mvc.perform(get("/admin/users")).andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isArray());
        verify(service).getAllUsers(argThat(p -> p.getPageNumber() == 0 && p.getPageSize() == 10
                && p.getSort().getOrderFor("createdAt").isDescending()), any());
    }

    @Test
    void listPassesSearchAndAscendingSort() throws Exception {
        when(service.getAllUsers(any(), any())).thenReturn(PageableResponse.<List<UserForAdminResponse>>builder()
                .items(List.of(UserForAdminResponse.builder().userId("user-1").fullName("An").build())).build());
        mvc.perform(get("/admin/users").param("pageNum", "2").param("pageSize", "4")
                .param("sortBy", "fullName").param("sortDir", "ASC").param("search", "An"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].userId").value("user-1"));
        verify(service).getAllUsers(argThat(p -> p.getPageNumber() == 1 && p.getPageSize() == 4
                && p.getSort().getOrderFor("fullName").isAscending()), argThat(r -> "An".equals(r.getSearch())));
    }

    @Test
    void listReportsServiceFailure() throws Exception {
        when(service.getAllUsers(any(), any())).thenThrow(new RuntimeException("List unavailable"));
        mvc.perform(get("/admin/users")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("List unavailable"));
    }

    static Stream<Arguments> invalidPagination() {
        return Stream.of(Arguments.of("pageNum", "0"), Arguments.of("pageNum", "-1"),
                Arguments.of("pageSize", "0"), Arguments.of("pageSize", "-2"));
    }

    @ParameterizedTest
    @MethodSource("invalidPagination")
    void listRejectsNonPositivePagination(String field, String value) throws Exception {
        mvc.perform(get("/admin/users").param(field, value)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @MethodSource("invalidNumberTypes")
    void listReturnsBadRequestForNonNumericPagination(String field, String value) throws Exception {
        mvc.perform(get("/admin/users").param(field, value)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    static Stream<Arguments> invalidNumberTypes() {
        return Stream.of(Arguments.of("pageNum", "abc"), Arguments.of("pageSize", "1.5"));
    }

    @Test
    void listDefaultsUnknownSortDirectionToDescending() throws Exception {
        when(service.getAllUsers(any(), any())).thenReturn(PageableResponse.<List<UserForAdminResponse>>builder()
                .items(List.of()).build());
        mvc.perform(get("/admin/users").param("sortDir", "SIDEWAYS")).andExpect(status().isOk());
        verify(service).getAllUsers(argThat(p -> p.getSort().getOrderFor("createdAt").isDescending()), any());
    }
}
