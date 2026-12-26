package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.CustomAnnotation.RequiresFeature;
import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.ApiResponse;
import com.e_commerce.eCommerce.dto.OrderUpdatRequestDTO;
import com.e_commerce.eCommerce.service.AdminOrderService;
import com.e_commerce.eCommerce.service.CustomUserDetail;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/vendor")
@Slf4j

@AllArgsConstructor
public class AdminOrderController {
    private final AdminOrderService adminOrderService;

    @PreAuthorize("hasRole('ADMIN')")
    @RequiresFeature("PRODUCT_MANAGEMENT")
    @PatchMapping(
            value = "/s2/v1/order/status",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ApiResponse<String>> updateOrderStatusByAdmin(@AuthenticationPrincipal CustomUserDetail userDetail,
                                                                        @RequestBody OrderUpdatRequestDTO orderUpdatRequestDTO,
                                                                        HttpServletRequest request) {
        String message = adminOrderService.updateStatus(userDetail, orderUpdatRequestDTO,request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        new ApiResponse<>(
                                true,
                                "product Updated",
                                message
                        )
                );
    }
    @GetMapping("/s2/v1/orders/{orderId}/invoice")
    public ResponseEntity<ApiResponse<String>> getOrderInvoiceAdmin(@AuthenticationPrincipal CustomUserDetail userDetail,
                                                                        @PathVariable String orderId,
                                                                        HttpServletRequest request) {
        String url=adminOrderService.getOrderInvoice(orderId, TenantContext.getTenantId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        new ApiResponse<>(
                                true,
                                "Pdf Url",
                                url
                        )
                );

    }
    @PostMapping("/s2/v1/orders/{orderId}/invoice")
    public ResponseEntity<ApiResponse<String>> generateInvoice(@AuthenticationPrincipal CustomUserDetail userDetail,
                                                                    @PathVariable String orderId,
                                                                    HttpServletRequest request) {
        String url=adminOrderService.generatePdfInvoice(orderId, TenantContext.getTenantId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        new ApiResponse<>(
                                true,
                                url,
                                url
                        )
                );

    }
    }



