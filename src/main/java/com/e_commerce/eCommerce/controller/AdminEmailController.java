
package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.dto.ApiResponse;

import com.e_commerce.eCommerce.dto.request.VendorEmailConfigurationRequestDto;
import com.e_commerce.eCommerce.service.CustomUserDetail;
import com.e_commerce.eCommerce.service.EmailConfigService;
import com.e_commerce.eCommerce.config.TenantContext;


import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/admin/s1/v1/email-config")
@RequiredArgsConstructor
public class AdminEmailController {

    private final EmailConfigService emailConfigService;

    @GetMapping
    public ResponseEntity<ApiResponse<?>> getEmailConfig(
            @AuthenticationPrincipal CustomUserDetail userDetail) {

        String tenantId = TenantContext.getTenantId();

        Object response = emailConfigService.findVendorEmailConfig(
                userDetail, tenantId
        );

        return ResponseEntity.ok(
                new ApiResponse<>(true,
                        "Email configuration fetched successfully",
                        response)
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<?>> createEmailConfig(
            @RequestBody VendorEmailConfigurationRequestDto request,
            @AuthenticationPrincipal CustomUserDetail userDetail) {

        String tenantId = TenantContext.getTenantId();

        emailConfigService.saveVendorEmailConfig(
                request, userDetail, tenantId
        );

        return ResponseEntity.ok(
                new ApiResponse<>(true,
                        "Email configuration created successfully",
                        null)
        );
    }

    @PutMapping
    public ResponseEntity<ApiResponse<?>> updateEmailConfig(
            @RequestBody VendorEmailConfigurationRequestDto request,
            @AuthenticationPrincipal CustomUserDetail userDetail) {

        String tenantId = TenantContext.getTenantId();

        emailConfigService.updateVendorEmailConfig(
                request, userDetail, tenantId
        );

        return ResponseEntity.ok(
                new ApiResponse<>(true,
                        "Email configuration updated successfully",
                        null)
        );
    }


    @PostMapping("/test-connection")
    public ResponseEntity<ApiResponse<?>> testConnection(
            @AuthenticationPrincipal CustomUserDetail userDetail) {

        String tenantId = TenantContext.getTenantId();

         emailConfigService.testConnection(
                 tenantId
        );

        return ResponseEntity.ok(
                new ApiResponse<>(true,
                        "Email connection tested successfully",
                        null)
        );
    }

    @PostMapping("/send-test")
    public ResponseEntity<ApiResponse<?>> sendTestEmail(
            @RequestBody Map<String, String> request,
            @AuthenticationPrincipal CustomUserDetail userDetail) {

        String tenantId = TenantContext.getTenantId();

        String recipient = request.get("recipient");

//        String message = emailConfigService.sendTestEmail(
//                recipient, userDetail, tenantId
//        );

        return ResponseEntity.ok(
                new ApiResponse<>(true, "Test mail Sent Successfully", null)
        );
    }

    @PatchMapping("/status")
    public ResponseEntity<ApiResponse<?>> changeEmailConfigStatus(
            @RequestBody Map<String, String> request,
            @AuthenticationPrincipal CustomUserDetail userDetail) {

        String tenantId = TenantContext.getTenantId();

        String message = emailConfigService.disableConfigAdmin(
                userDetail, request
        );

        return ResponseEntity.ok(
                new ApiResponse<>(true, message, null)
        );
    }
}
