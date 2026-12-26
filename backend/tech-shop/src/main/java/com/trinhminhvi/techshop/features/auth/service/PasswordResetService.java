package com.trinhminhvi.techshop.features.auth.service;

import com.trinhminhvi.techshop.features.auth.dto.request.ForgotPasswordRequest;
import com.trinhminhvi.techshop.features.auth.dto.request.ResetPasswordRequest;

public interface PasswordResetService {

    void requestPasswordReset(ForgotPasswordRequest request, String clientIp);

    void resetPassword(ResetPasswordRequest request);
}
