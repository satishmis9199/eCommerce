package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.dto.response.TokenVerificationResponse;
import com.e_commerce.eCommerce.entity.User;
import jakarta.servlet.http.HttpServletRequest;

public interface PasswordResetService {

    String initiatePasswordSetup(User user, HttpServletRequest request);

    TokenVerificationResponse verifyToken(String rawToken);
    void resetPassword(String rawToken, String newPassword);
}
