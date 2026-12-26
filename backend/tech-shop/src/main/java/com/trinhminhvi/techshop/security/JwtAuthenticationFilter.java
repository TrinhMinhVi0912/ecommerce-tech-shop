package com.trinhminhvi.techshop.security;

import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.NotFoundException;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trinhminhvi.techshop.common.ApiResponse;
import com.trinhminhvi.techshop.exception.ErrorCode;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.trinhminhvi.techshop.features.user.entity.User;
import com.trinhminhvi.techshop.features.user.repository.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        // CorsFilter đã xử lý CORS, nhưng vẫn nên bỏ qua OPTIONS để tránh lỗi
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader("Authorization");

        // Không có token -> cho request đi tiếp
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        try {

            // Validate JWT
            jwtService.validateToken(token);

            // Lấy user
            String userId = jwtService.extractUserIdFromToken(token);

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new NotFoundException(ErrorCode.USER_NOT_FOUND));

            // Kiểm tra tài khoản bị khóa
            if (!user.isEnabled()) {
                writeError(response, ErrorCode.ACCOUNT_DISABLED);
                return;
            }

            // Thu hồi JWT cũ phát hành trước lần đổi/đặt lại mật khẩu gần nhất
            if (user.getPasswordChangedAt() != null) {
                Date issuedAt = jwtService.getIssuedAt(token);
                Instant revokedAt = user.getPasswordChangedAt()
                        .atZone(ZoneId.systemDefault())
                        .toInstant()
                        .truncatedTo(ChronoUnit.SECONDS);
                if (issuedAt == null || issuedAt.toInstant().isBefore(revokedAt)) {
                    writeError(response, ErrorCode.INVALID_TOKEN);
                    return;
                }
            }

            // Chỉ set Authentication nếu chưa có
            if (SecurityContextHolder.getContext().getAuthentication() == null) {

                CustomUserDetails userDetails = new CustomUserDetails(user);

                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        userDetails,
                        null,
                        userDetails.getAuthorities());

                authentication.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request));

                SecurityContextHolder.getContext().setAuthentication(authentication);
            }

        } catch (Exception e) {
            writeError(response, ErrorCode.INVALID_TOKEN);
            return;
        }

        // Chỉ gọi đúng một lần
        filterChain.doFilter(request, response);
    }

    private void writeError(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getStatus().value());
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(errorCode.getCode(), errorCode.getMessage()));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {

        String path = request.getServletPath();
        String method = request.getMethod();

        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }

    return path.equals("/auth/login") 
            || path.equals("/auth/register")
            || path.equals("/auth/forgot-password")
            || path.equals("/auth/reset-password")
            || path.startsWith("/products")
            || path.startsWith("/brands")
            || path.startsWith("/categories")
            || path.startsWith("/images")
            || path.startsWith("/banners");
    }
}
