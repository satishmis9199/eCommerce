package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.ApiResponse;
import com.e_commerce.eCommerce.dto.request.VendorEmailConfigurationRequestDto;
import com.e_commerce.eCommerce.dto.response.VendorEmailConfigurationResponseDto;
import com.e_commerce.eCommerce.service.CustomUserDetail;
import com.e_commerce.eCommerce.service.EmailConfigService;
import com.e_commerce.eCommerce.service.EmailService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.checkerframework.checker.units.qual.A;
import org.checkerframework.checker.units.qual.C;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@AllArgsConstructor
@Slf4j
public class EmailConfigController {
    private final EmailConfigService emailConfigService;

    @GetMapping("/vendor/s1/v1/email-config")
    public ResponseEntity<ApiResponse<VendorEmailConfigurationResponseDto>> vendorEnailConfig(@AuthenticationPrincipal CustomUserDetail userDetail){
        String tenantId= TenantContext.getTenantId();
        log.info("inside email Config");
        VendorEmailConfigurationResponseDto vendorEmailConfigurationResponseDto=emailConfigService.findVendorEmailConfig(userDetail,tenantId);
        return ResponseEntity.status(HttpStatus.OK)
                .body(
                        new ApiResponse<>
                                (
                                        true,
                                        "Email Configuration For Vendor",
                                        vendorEmailConfigurationResponseDto

                                )
                );
    }
    @PostMapping("/vendor/s1/v1/email-config/test-connection")
    public ResponseEntity<ApiResponse<?>> testConnecction(@AuthenticationPrincipal CustomUserDetail userDetail){
        String tenantId= TenantContext.getTenantId();
        emailConfigService.testConnection(tenantId);
        return ResponseEntity.status(HttpStatus.OK)
                .body(
                        new ApiResponse<>
                                (
                                        true,
                                        "test Connection",
                                        null

                                )
                );
    }
    @PostMapping("/vendor/s1/v1/email-config")
    public ResponseEntity<ApiResponse<Void>> saveVendorEmailConfig(
            @RequestBody VendorEmailConfigurationRequestDto request,
            @AuthenticationPrincipal CustomUserDetail userDetail) {

        String tenantId = TenantContext.getTenantId();

        log.info("Saving email configuration for tenant: {}", tenantId);

        emailConfigService.saveVendorEmailConfig(request, userDetail, tenantId);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(
                        true,
                        "Email configuration saved successfully",
                        null
                ));
    }
    @PutMapping("/vendor/s1/v1/email-config")
    public ResponseEntity<ApiResponse<Void>> updateVendorEmailConfig(
            @RequestBody VendorEmailConfigurationRequestDto request,
            @AuthenticationPrincipal CustomUserDetail userDetail) {

        String tenantId = TenantContext.getTenantId();

        log.info("Updating email configuration for tenant: {}", tenantId);

        emailConfigService.updateVendorEmailConfig(
                request, userDetail, tenantId
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Email configuration updated successfully",
                        null
                )
        );
    }
    @PatchMapping("/vendor/s1/v1/email-config/status")
    public ResponseEntity<ApiResponse<?>> disableConfig(@AuthenticationPrincipal CustomUserDetail userDetail, @RequestBody Map<String,Boolean> map){
        String messsage=emailConfigService.disableConfig(userDetail,map);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,messsage,null
                )
        );
    }
}
