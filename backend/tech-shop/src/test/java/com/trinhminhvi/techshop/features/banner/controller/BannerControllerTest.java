package com.trinhminhvi.techshop.features.banner.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.banner.dto.response.BannerResponse;
import com.trinhminhvi.techshop.features.banner.service.BannerService;

class BannerControllerTest {
    private BannerService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(BannerService.class);
        mvc = MockMvcBuilders.standaloneSetup(new BannerController(service), new UserBannerController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    // GET /banners
    @ParameterizedTest
    @ValueSource(ints = {0, 2})
    void activeBannersReturnsAvailableItems(int count) throws Exception {
        var items = count == 0 ? List.<BannerResponse>of() : List.of(
                BannerResponse.builder().bannerId(1).build(), BannerResponse.builder().bannerId(2).build());
        when(service.getActiveBanner()).thenReturn(items);
        mvc.perform(get("/banners")).andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(count));
    }

    @Test
    void activeBannersReportsFailure() throws Exception {
        when(service.getActiveBanner()).thenThrow(new RuntimeException("Unavailable"));
        mvc.perform(get("/banners")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
    }

    // POST /admin/banners
    @ParameterizedTest
    @ValueSource(strings = {"Summer", "Laptop week"})
    void createPassesTitleAndImage(String title) throws Exception {
        var image = new MockMultipartFile("image", "banner.png", "image/png", new byte[] {1, 2});
        when(service.createBanner(eq(title), any())).thenReturn(BannerResponse.builder().title(title).build());
        mvc.perform(multipart("/admin/banners").file(image).param("title", title))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value(title));
        verify(service).createBanner(eq(title), any());
    }

    @Test
    void createReportsBlankTitleFromService() throws Exception {
        var image = new MockMultipartFile("image", "banner.png", "image/png", new byte[] {1});
        when(service.createBanner(eq(" "), any())).thenThrow(new RuntimeException("Title is required."));
        mvc.perform(multipart("/admin/banners").file(image).param("title", " "))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Title is required."));
    }

    // GET /admin/banners
    @ParameterizedTest
    @ValueSource(ints = {1, 3})
    void listPassesPage(int page) throws Exception {
        when(service.getAllBanner(any())).thenReturn(PageableResponse.<List<BannerResponse>>builder().items(List.of()).build());
        mvc.perform(get("/admin/banners").param("pageNum", String.valueOf(page)).param("search", "sale"))
                .andExpect(status().isOk());
        verify(service).getAllBanner(argThat(r -> r.getPageNum() == page && "sale".equals(r.getSearch())));
    }

    @Test
    void listReportsInvalidPageFromService() throws Exception {
        when(service.getAllBanner(any())).thenThrow(new IllegalArgumentException("Invalid page"));
        mvc.perform(get("/admin/banners").param("pageNum", "0")).andExpect(status().isBadRequest());
    }

    // PATCH /admin/banners/{bannerId}/active
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void statusPassesBoolean(boolean active) throws Exception {
        when(service.updateBannerStatus(eq(1), any())).thenReturn(BannerResponse.builder().isActive(active).build());
        mvc.perform(patch("/admin/banners/1/active").contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":" + active + "}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(active));
        verify(service).updateBannerStatus(eq(1), argThat(r -> Boolean.valueOf(active).equals(r.getActive())));
    }

    @Test
    void statusReportsMissingBanner() throws Exception {
        when(service.updateBannerStatus(eq(99), any())).thenThrow(new RuntimeException("Banner not found."));
        mvc.perform(patch("/admin/banners/99/active").contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}"))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"active\":null}"})
    void statusRequiresActiveValue(String body) throws Exception {
        mvc.perform(patch("/admin/banners/1/active").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    // DELETE /admin/banners/{bannerId}
    @ParameterizedTest
    @ValueSource(ints = {1, 4})
    void deleteDelegatesId(int id) throws Exception {
        mvc.perform(delete("/admin/banners/{id}", id)).andExpect(status().isOk());
        verify(service).deleteBanner(id);
    }

    @Test
    void deleteReportsMissingBanner() throws Exception {
        doThrow(new RuntimeException("Banner not found.")).when(service).deleteBanner(99);
        mvc.perform(delete("/admin/banners/99")).andExpect(status().isBadRequest());
    }
}
