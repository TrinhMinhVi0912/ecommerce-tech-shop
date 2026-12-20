package com.trinhminhvi.techshop.features.user.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.trinhminhvi.techshop.exception.GlobalExceptionHandler;
import com.trinhminhvi.techshop.features.user.dto.response.UpdateProfileResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserProfileResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserResponse;
import com.trinhminhvi.techshop.features.user.service.UserService;
import com.trinhminhvi.techshop.security.CustomUserDetails;
import com.trinhminhvi.techshop.security.JwtService;

class UserProfileControllerTest {
    private UserService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(UserService.class);
        var user = mock(CustomUserDetails.class);
        when(user.getUserId()).thenReturn("user-1");
        mvc = MockMvcBuilders.standaloneSetup(new UserController(service, mock(JwtService.class)))
                .setCustomArgumentResolvers(new ControllerTestPrincipalResolver(user))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    // GET /users/profile
    @ParameterizedTest
    @ValueSource(strings = {"An", "Binh"})
    void profileReturnsUserData(String name) throws Exception {
        when(service.getProfile("user-1")).thenReturn(UserProfileResponse.builder().fullName(name).build());
        mvc.perform(get("/users/profile")).andExpect(status().isOk()).andExpect(jsonPath("$.data.fullName").value(name));
    }

    @Test
    void profileReportsMissingUser() throws Exception {
        when(service.getProfile("user-1")).thenThrow(new RuntimeException("User not found"));
        mvc.perform(get("/users/profile")).andExpect(status().isBadRequest());
    }

    // POST /users/change-profile
    @ParameterizedTest
    @ValueSource(strings = {"An", "Binh"})
    void updatePassesProfileFields(String name) throws Exception {
        when(service.updateInfo(any(), eq("user-1"))).thenReturn(UpdateProfileResponse.builder().fullName(name).build());
        mvc.perform(post("/users/change-profile").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"" + name + "\",\"phone\":\"0901234567\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.fullName").value(name));
        verify(service).updateInfo(argThat(r -> name.equals(r.getFullName()) && "0901234567".equals(r.getPhone())), eq("user-1"));
    }

    @Test
    void updateReportsMissingUser() throws Exception {
        when(service.updateInfo(any(), eq("user-1"))).thenThrow(new RuntimeException("User not found"));
        mvc.perform(post("/users/change-profile").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"An\"}"))
                .andExpect(status().isBadRequest());
    }

    // Profile updates currently overwrite both fields, so an empty body object should be rejected.
    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"fullName\":null,\"phone\":null}", "{\"fullName\":\"  \",\"phone\":\"  \"}"})
    void updateRejectsEmptyProfile(String body) throws Exception {
        mvc.perform(post("/users/change-profile").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    // PATCH /users/me/avatar
    @ParameterizedTest
    @ValueSource(strings = {"avatar.png", "avatar.jpg"})
    void uploadPassesAvatarPart(String filename) throws Exception {
        when(service.uploadAvatar(eq("user-1"), any())).thenReturn(UserResponse.builder().userId("user-1").build());
        var file = new MockMultipartFile("avatar", filename, "image/" + (filename.endsWith("png") ? "png" : "jpeg"),
                new byte[] {1, 2});
        mvc.perform(multipart(HttpMethod.PATCH, "/users/me/avatar").file(file))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.userId").value("user-1"));
        verify(service).uploadAvatar(eq("user-1"), argThat(f -> filename.equals(f.getOriginalFilename())));
    }

    @Test
    void uploadReportsServiceFailure() throws Exception {
        when(service.uploadAvatar(eq("user-1"), any())).thenThrow(new RuntimeException("Upload failed"));
        var file = new MockMultipartFile("avatar", "avatar.png", "image/png", new byte[] {1});
        mvc.perform(multipart(HttpMethod.PATCH, "/users/me/avatar").file(file))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadRequiresAvatarPart() throws Exception {
        mvc.perform(multipart(HttpMethod.PATCH, "/users/me/avatar")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
