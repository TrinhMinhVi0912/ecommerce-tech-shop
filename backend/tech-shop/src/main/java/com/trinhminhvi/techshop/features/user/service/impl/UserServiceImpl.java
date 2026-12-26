package com.trinhminhvi.techshop.features.user.service.impl;

import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.ForbiddenException;
import com.trinhminhvi.techshop.exception.InternalServerException;
import com.trinhminhvi.techshop.exception.UnauthorizedException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import com.trinhminhvi.techshop.util.TransactionalFiles;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.trinhminhvi.techshop.common.PageableResponse;
import com.trinhminhvi.techshop.common.enums.ImageExtension;
import com.trinhminhvi.techshop.features.user.dto.request.ChangePasswordRequest;
import com.trinhminhvi.techshop.features.user.dto.request.GetUsersRequest;
import com.trinhminhvi.techshop.features.user.dto.request.UpdateProfileUserRequest;
import com.trinhminhvi.techshop.features.user.dto.request.UpdateUserStatusRequest;
import com.trinhminhvi.techshop.features.user.dto.response.UpdateProfileResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserForAdminResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserProfileResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserResponse;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.mapper.UserMapper;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;
import com.trinhminhvi.techshop.features.user.service.UserService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;

    private final PasswordEncoder passwordEncoder;

    private static final String UPLOAD_DIR = "backend/tech-shop/src/main/resources/static/images/avatars";

    // Helper dành cho uploads avatar

    private void validateAvatar(MultipartFile avatar) {

        if (avatar == null || avatar.isEmpty()) {
            throw new BadRequestException(ErrorCode.AVATAR_CANNOT_BE_EMPTY);
        }

        String filename = avatar.getOriginalFilename();

        if (filename == null || !filename.contains(".")) {
            throw new BadRequestException(ErrorCode.INVALID_AVATAR_FILE);
        }

        String extension = filename.substring(filename.lastIndexOf('.') + 1);

        if (!ImageExtension.isSupported(extension)) {
            throw new BadRequestException(ErrorCode.ONLY_JPG_JPEG_PNG_AND_WEBP_IMAGES_ARE_ALLOWED);
        }

        long maxSize = 5 * 1024 * 1024L; // 5MB

        if (avatar.getSize() > maxSize) {
            throw new BadRequestException(ErrorCode.AVATAR_SIZE_MUST_NOT_EXCEED_5MB);
        }
    }

    private String saveAvatar(MultipartFile avatar) {

        try {
            String originalFilename = avatar.getOriginalFilename();

            String extension = originalFilename.substring(
                    originalFilename.lastIndexOf('.') + 1);

            String newFileName = UUID.randomUUID() + "." + extension;

            Path uploadPath = Paths.get(UPLOAD_DIR);

            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            Path filePath = uploadPath.resolve(newFileName);

            Files.copy(
                    avatar.getInputStream(),
                    filePath,
                    StandardCopyOption.REPLACE_EXISTING);
            TransactionalFiles.deleteOnRollback(filePath);

            return "/images/avatars/" + newFileName;

        } catch (IOException e) {
            throw new InternalServerException(ErrorCode.UPLOAD_AVATAR_FAILED, e);
        }
    }

    @Transactional
    @Override
    public UpdateProfileResponse updateInfo(UpdateProfileUserRequest updateProfileUserRequest, String userId) {
        User user = userRepository.findById(userId).orElseThrow(
                () -> new NotFoundException(ErrorCode.USER_NOT_FOUND));
        if (!updateProfileUserRequest.isValidUpdate()) {
            throw new BadRequestException(ErrorCode.PROVIDE_AT_LEAST_ONE_NON_BLANK_PROFILE_FIELD);
        }
        if (updateProfileUserRequest.getFullName() != null) {
            user.setFullName(updateProfileUserRequest.getFullName());
        }
        if (updateProfileUserRequest.getPhone() != null) {
            user.setPhone(updateProfileUserRequest.getPhone());
        }

        return userMapper.toUpdateProfileResponse(user);

    }

    @Override
    @Transactional
    public void updatePassword(ChangePasswordRequest changePasswordRequest, String userId) {

        User user = userRepository.findById(userId).orElseThrow(
                () -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

        if (!changePasswordRequest.getNewPassword().equals(changePasswordRequest.getConfirmPassword())) {
            throw new BadRequestException(ErrorCode.CONFIRM_PASSWORD_DONT_MATCH);
        }

        if (changePasswordRequest.getNewPassword().equals(changePasswordRequest.getOldPassword())) {
            throw new BadRequestException(ErrorCode.NEW_PASSWORD_MUST_BE_DIFFERENT_FROM_CURRENT_PASSWORD);
        }

        if (!passwordEncoder.matches(changePasswordRequest.getOldPassword(), user.getPassword())) {
            throw new UnauthorizedException(ErrorCode.CURRENT_PASSWORD_IS_INCORRECT);
        }
        user.setPassword(passwordEncoder.encode(changePasswordRequest.getNewPassword()));
    }

    private UserResponse buildUserResponse(User user) {
        return UserResponse.builder()
                .userId(user.getUserId())
                .fullName(user.getFullName())
                .avatarUrl(user.getAvatarPath())
                .build();
    }

    private void deleteOldAvatar(User user) {
        String oldAvatarPath = user.getAvatarPath();

        if (oldAvatarPath == null || oldAvatarPath.isBlank()) {
            return;
        }

        String fileName = oldAvatarPath.substring(oldAvatarPath.lastIndexOf('/') + 1);
        TransactionalFiles.deleteAfterCommit(Paths.get(UPLOAD_DIR).resolve(fileName));
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(String userId) {

        User user = userRepository.findByIdWithAddresses(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

        return userMapper.toUserProfileResponse(user);
    }

    @Override
    @Transactional
    public UserResponse uploadAvatar(
            String userId,
            MultipartFile avatar) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

        validateAvatar(avatar);

        String avatarPath = saveAvatar(avatar);

        deleteOldAvatar(user);

        user.setAvatarPath(avatarPath);

        User savedUser = userRepository.save(user);

        return buildUserResponse(savedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public PageableResponse<List<UserForAdminResponse>> getAllUsers(
            Pageable pageable,
            GetUsersRequest request) {

        Page<User> pageUsers = userRepository.searchUsers(
                request.getSearch(),
                pageable);

        List<UserForAdminResponse> responses = pageUsers.getContent()
                .stream()
                .map(user -> UserForAdminResponse.builder()
                        .userId(user.getUserId())
                        .fullName(user.getFullName())
                        .userName(user.getUserName())
                        .email(user.getEmail())
                        .phone(user.getPhone())
                        .enabled(user.isEnabled())
                        .avatarUrl(user.getAvatarPath())
                        .createdAt(user.getCreatedAt())
                        .build())
                .toList();

        return PageableResponse.<List<UserForAdminResponse>>builder()
                .pageNum(request.getPageNum())
                .pageSize(request.getPageSize())
                .totalElements(pageUsers.getTotalElements())
                .totalPages(pageUsers.getTotalPages())
                .items(responses)
                .build();
    }

    @Override
    @Transactional
    public UserForAdminResponse updateUserStatus(
            String adminId,
            String userId,
            UpdateUserStatusRequest request) {

        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.ADMIN_NOT_FOUND));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

        // Không cho admin tự khóa chính mình
        if (admin.getUserId().equals(user.getUserId())) {
            throw new ForbiddenException(ErrorCode.YOU_CANNOT_DISABLE_YOUR_OWN_ACCOUNT);
        }

        // Không cho khóa tài khoản ADMIN khác
        if ("ADMIN".equalsIgnoreCase(user.getRole().getName())) {
            throw new ForbiddenException(ErrorCode.CANNOT_CHANGE_STATUS_OF_ANOTHER_ADMINISTRATOR);
        }

        user.setEnabled(request.isEnabled());

        userRepository.save(user);

        return UserForAdminResponse.builder()
                .userId(user.getUserId())
                .fullName(user.getFullName())
                .userName(user.getUserName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .enabled(user.isEnabled())
                .avatarUrl(user.getAvatarPath())
                .createdAt(user.getCreatedAt())
                .build();
    }

}
