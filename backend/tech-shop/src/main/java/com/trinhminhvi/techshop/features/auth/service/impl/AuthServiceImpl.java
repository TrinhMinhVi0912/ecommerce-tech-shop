package com.trinhminhvi.techshop.features.auth.service.impl;

import com.trinhminhvi.techshop.exception.NotFoundException;
import com.trinhminhvi.techshop.exception.ForbiddenException;
import com.trinhminhvi.techshop.exception.BadRequestException;
import com.trinhminhvi.techshop.exception.ConflictException;
import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.UnauthorizedException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.trinhminhvi.techshop.features.auth.dto.request.LoginRequest;
import com.trinhminhvi.techshop.features.auth.dto.request.RegisterRequest;
import com.trinhminhvi.techshop.features.auth.dto.response.LoginResponse;
import com.trinhminhvi.techshop.features.auth.dto.response.RegisterResponse;
import com.trinhminhvi.techshop.features.auth.entity.InvalidToken;
import com.trinhminhvi.techshop.features.auth.repository.InvalidTokenRepository;
import com.trinhminhvi.techshop.features.auth.service.AuthService;
import com.trinhminhvi.techshop.security.JwtService;
import com.trinhminhvi.techshop.features.user.dto.response.UserDetailResponse;
import com.trinhminhvi.techshop.features.user.dto.response.UserResponse;
import com.trinhminhvi.techshop.features.user.entity.Role;
import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.mapper.UserMapper;
import com.trinhminhvi.techshop.features.user.repository.RoleRepository;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor // tao constructor cac tham so de spring tim bean vao
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final InvalidTokenRepository invalidTokenRepository;

    private final UserMapper userMapper;

    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Override
    public RegisterResponse register(RegisterRequest request) {

        // Check User Name
        if (userRepository.findByUserName(request.getUserName()).isPresent()) {
            throw new ConflictException(ErrorCode.USERNAME_ALREADY_EXIST);
        }

        // Check email
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new ConflictException(ErrorCode.EMAIL_ALREADY_EXIST);
        }
        // Check phone
        if (userRepository.findByPhone(request.getPhone()).isPresent()) {
            throw new ConflictException(ErrorCode.PHONE_NUMBER_ALREADY_EXIST);
        }
        // map từ request sang user
        User user = userMapper.toUser(request);

        user.setCreatedAt(LocalDateTime.now());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEnabled(true);

        Role role = roleRepository.findByName("USER").orElseThrow(
                () -> new NotFoundException(ErrorCode.ROLE_NOT_FOUND));

        user.setRole(role);
        user.setAvatarPath("/images/default.jpg");
        userRepository.save(user);

        return userMapper.toRegisterResponse(user);

    }

    @Override
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUserName(request.getUserName())
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));
        if (!user.isEnabled()) {
            throw new ForbiddenException(ErrorCode.TAI_KHOAN_A_BI_KHOA);
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new UnauthorizedException(ErrorCode.INVALID_PASSWORD);
        }
        String token = jwtService.generateToken(user);
        return LoginResponse
                .builder()
                .email(user.getEmail())
                .userName(user.getUserName())
                .role(user.getRole().getName())
                .token(token)
                .build();
    }

    @Override
    public void logout(String token) {

        // check token hop le
        // ham nay tra ve true no token hop le va ne co loi thi da throws day du
        jwtService.validateToken(token);

        // check blacklist
        if (invalidTokenRepository.existsByToken(token)) {
            throw new UnauthorizedException(ErrorCode.TOKEN_ALREADY_LOGGED_OUT);
        }

        Date expiration = jwtService.getExpiration(token);

        InvalidToken invalidToken = InvalidToken.builder()
                .token(token)
                .expiredAt(expiration.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime())
                .build();

        invalidTokenRepository.save(invalidToken);
    }

    @Override
    public boolean introspectToken(String token) {
        return jwtService.validateToken(token);
    }

    public UserDetailResponse getCurrentUser(String userId) {
        // Lấy user từ token đã được xác thực
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

        // Map sang response
        UserDetailResponse userResponse = UserDetailResponse.builder()
                .userId(user.getUserId())
                .userName(user.getUserName())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .role(user.getRole().getName())
                .avatarUrl(user.getAvatarPath())
                .build();
        return userResponse;
    }

}
