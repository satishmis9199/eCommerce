package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.entity.PreAuthToken;
import com.e_commerce.eCommerce.service.PreAuthTokenService;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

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
                System.out.println("Token value in 2fa "+token);
                return "redirect:/home1.html";
            }

            PreAuthToken session =
                    preAuthTokenService.validateToken(
                            token,
                            TenantContext.getTenantId()
                    );

            return "dual-verification";

        } catch (Exception ex) {

            Cookie cookie =
                    new Cookie("PRE_AUTH_TOKEN", "");

            cookie.setHttpOnly(true);
            cookie.setSecure(true);
            cookie.setPath("/api/u1/v1/auth/2fa");
            cookie.setMaxAge(0);

            response.addCookie(cookie);

            return "redirect:/home1.html?error=invalid-session";
        }
    }
}