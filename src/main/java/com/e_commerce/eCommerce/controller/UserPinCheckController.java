package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.ApiResponse;
import com.e_commerce.eCommerce.dto.response.PincodeCheckResponse;
import com.e_commerce.eCommerce.service.CartsService;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;



@RestController
@RequestMapping("/user/u1/v1")
@AllArgsConstructor

public class UserPinCheckController {
    private final CartsService cartsService;
    @GetMapping("/address/check-pincode")
    public ResponseEntity<ApiResponse<?>> checkPincode(@RequestParam("pincode") String pincode) {
        String tenantI= TenantContext.getTenantId();
        if (pincode == null || !pincode.matches("\\d{6}")) {
            return ResponseEntity.badRequest().body(new ApiResponse<>(false, "Invalid pincode"));
        }
        PincodeCheckResponse data = cartsService.checkAvailability(pincode,tenantI);
        return ResponseEntity.ok(new ApiResponse<>(true, data.message(), data));
    }

}
