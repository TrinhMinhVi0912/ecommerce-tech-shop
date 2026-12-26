package com.trinhminhvi.techshop.features.auth.controller;

import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.UnauthorizedException;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trinhminhvi.techshop.features.auth.dto.request.ForgotPasswordRequest;
import com.trinhminhvi.techshop.features.auth.dto.request.LoginRequest;
import com.trinhminhvi.techshop.features.auth.dto.request.RegisterRequest;
import com.trinhminhvi.techshop.features.auth.dto.request.ResetPasswordRequest;
import com.trinhminhvi.techshop.features.auth.dto.response.LoginResponse;
import com.trinhminhvi.techshop.features.auth.dto.response.RegisterResponse;
import com.trinhminhvi.techshop.features.auth.service.AuthService;
import com.trinhminhvi.techshop.features.auth.service.PasswordResetService;
import jakarta.validation.Valid;
import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.security.CustomUserDetails;
import com.trinhminhvi.techshop.features.user.dto.response.UserDetailResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserResponse;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
@Slf4j
public class AuthController {
    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<RegisterResponse>> register(@RequestBody RegisterRequest request) {
        System.out.println(request.getEmail() + "\n" + request.getUserName());
        return ResponseEntity.ok(ApiResponse.<RegisterResponse>builder()
                .success(true)
                .message("Register Successfully")
                .data(authService.register(request))
                .build());
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(
                ApiResponse.success(authService.login(request), "Login Successfully"));
    }

    @PostMapping("/logout")
    public ApiResponse<Object> logout(HttpServletRequest request) {

        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new UnauthorizedException(ErrorCode.TOKEN_IS_MISSING);
        }

        String token = authHeader.substring(7);

        authService.logout(token);

        return ApiResponse.builder()
                .success(true)
                .message("Logout Successfully")
                .data(null)
                .build();
    }

    @PostMapping("/introspect")
    public ApiResponse<Object> introspect(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new UnauthorizedException(ErrorCode.TOKEN_IS_MISSING);
        }

        String token = authHeader.substring(7);
        boolean isValidated = authService.introspectToken(token);
        return ApiResponse.builder()
                .success(isValidated)
                .message("Token is valid")
                .build();
    }

     @GetMapping("/me")
    public ApiResponse<UserDetailResponse> getCurrentUser(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        return ApiResponse.<UserDetailResponse>builder()
                .success(true)
                .message("Get current user successfully")
                .data(authService.getCurrentUser(currentUser.getUserId()))
                .build();
    }

    @PostMapping("/forgot-password")
    public ApiResponse<Object> forgotPassword(
            @RequestBody @Valid ForgotPasswordRequest request,
            HttpServletRequest httpRequest) {
        passwordResetService.requestPasswordReset(request, httpRequest.getRemoteAddr());
        return ApiResponse.builder()
                .success(true)
                .message("If the email is registered, password reset instructions have been sent.")
                .data(null)
                .build();
    }

    @PostMapping("/reset-password")
    public ApiResponse<Object> resetPassword(
            @RequestBody @Valid ResetPasswordRequest request) {
        passwordResetService.resetPassword(request);
        return ApiResponse.builder()
                .success(true)
                .message("Password has been reset successfully. Please log in again.")
                .data(null)
                .build();
    }


}
