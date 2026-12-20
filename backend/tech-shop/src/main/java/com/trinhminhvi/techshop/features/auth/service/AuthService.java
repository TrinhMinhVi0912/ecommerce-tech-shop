package com.trinhminhvi.techshop.features.auth.service;

import com.trinhminhvi.techshop.features.auth.dto.request.LoginRequest;
import com.trinhminhvi.techshop.features.auth.dto.request.RegisterRequest;
import com.trinhminhvi.techshop.features.auth.dto.response.LoginResponse;
import com.trinhminhvi.techshop.features.auth.dto.response.RegisterResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserDetailResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserResponse;

public interface AuthService {
     public RegisterResponse register(RegisterRequest request);
     public LoginResponse login(LoginRequest request);
     public void logout(String token);
     public boolean introspectToken(String token);
     public UserDetailResponse getCurrentUser(String userId);
}