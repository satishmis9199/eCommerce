
package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.entity.PreAuthToken;
import com.e_commerce.eCommerce.service.PreAuthTokenService;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Controller
@RequiredArgsConstructor
@RequestMapping("/api")
public class DualAuthPageController {

    private final PreAuthTokenService preAuthTokenService;

    @GetMapping("/dual-verification")
    public String openDualVerificationPage(
            @CookieValue(
                    name = "preAuthToken",
                    required = false
            ) String token,
            HttpServletResponse response
    ) {

        response.setHeader("Cache-Control", "no-store");

        try {

            if (token == null || token.isBlank()) {
                return redirectToError(
                        response,
                        "Authentication session not found. Please login again.",
                        "expired"
                );
            }

            PreAuthToken session =
                    preAuthTokenService.validateToken(
                            token,
                            TenantContext.getTenantId()
                    );

            return "dual-verification";

        } catch (Exception ex) {

            return redirectToError(
                    response,
                    "Your authentication session is invalid or expired. Please login again.",
                    "expired"
            );
        }
    }

    private String redirectToError(
            HttpServletResponse response,
            String message,
            String type
    ) {

        // Clear the pre-authentication cookie
        Cookie cookie = new Cookie("preAuthToken", "");

        cookie.setHttpOnly(true);
        cookie.setSecure(false); // true in production HTTPS
        cookie.setPath("/api");
        cookie.setMaxAge(0);

        response.addCookie(cookie);

        String encodedMessage = URLEncoder.encode(
                message,
                StandardCharsets.UTF_8
        );

        return "redirect:/dual-auth-error.html?type="
                + type
                + "&message="
                + encodedMessage;
    }
}
