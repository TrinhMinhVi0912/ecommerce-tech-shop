package com.trinhminhvi.techshop.features.user.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.trinhminhvi.techshop.features.auth.dto.request.RegisterRequest;
import com.trinhminhvi.techshop.features.auth.dto.response.RegisterResponse;
import com.trinhminhvi.techshop.features.user.dto.response.AddressResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UpdateProfileResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserProfileResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserResponse;
import com.trinhminhvi.techshop.features.user.entity.Address;
import com.trinhminhvi.techshop.features.user.entity.User;

@Mapper(componentModel = "spring")
public interface UserMapper {
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "role", ignore = true)
    User toUser(RegisterRequest request);

    RegisterResponse toRegisterResponse(User user);

    UpdateProfileResponse toUpdateProfileResponse(User user);

    UserProfileResponse toUserProfileResponse(User user);

    AddressResponse toAddressResponse(Address address);

    @Mapping(target = "avatarUrl", source = "avatarPath")
    UserResponse toUserResponse(User user);

}