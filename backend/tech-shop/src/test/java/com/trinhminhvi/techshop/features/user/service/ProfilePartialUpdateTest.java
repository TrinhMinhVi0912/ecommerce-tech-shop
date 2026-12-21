package com.trinhminhvi.techshop.features.user.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trinhminhvi.techshop.features.user.dto.request.UpdateProfileUserRequest;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.mapper.UserMapper;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;
import com.trinhminhvi.techshop.features.user.service.impl.UserServiceImpl;

@ExtendWith(MockitoExtension.class)
class ProfilePartialUpdateTest {
    @Mock private UserRepository users;
    @Mock private UserMapper mapper;
    @InjectMocks private UserServiceImpl service;

    @Test
    void changingNamePreservesPhone() {
        var user = User.builder().userId("user-1").fullName("Old").phone("123").build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
        service.updateInfo(UpdateProfileUserRequest.builder().fullName("New").build(), "user-1");
        assertEquals("New", user.getFullName());
        assertEquals("123", user.getPhone());
    }

    @Test
    void changingPhonePreservesName() {
        var user = User.builder().userId("user-1").fullName("Old").phone("123").build();
        when(users.findById("user-1")).thenReturn(Optional.of(user));
        service.updateInfo(UpdateProfileUserRequest.builder().phone("456").build(), "user-1");
        assertEquals("Old", user.getFullName());
        assertEquals("456", user.getPhone());
    }
}
