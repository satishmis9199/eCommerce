package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.dto.ApiResponse;
import com.e_commerce.eCommerce.dto.OrderTrackingResponseDto;
import com.e_commerce.eCommerce.service.OrderService;
import jakarta.annotation.Resource;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/u1/v1")
@AllArgsConstructor
@Slf4j
public class OrderTrackController {
    private final OrderService orderService;
    @GetMapping("/order/{token}/status")
    public ResponseEntity<ApiResponse<OrderTrackingResponseDto>> getorderTrackStatus(@PathVariable String token){
        log.info("Inside OrderTrackConytroller");
        String orderNumber=orderService.resolveOrderId(token);
        OrderTrackingResponseDto orderTrackingResponseDto=orderService.getTracking(orderNumber);
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Order Tracking detail",
                        orderTrackingResponseDto
                )
        );

    }
}
