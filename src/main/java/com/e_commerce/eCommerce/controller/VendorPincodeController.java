package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.ApiResponse;
import com.e_commerce.eCommerce.dto.request.PincodeStatusTogglerequest;
import com.e_commerce.eCommerce.dto.request.VendorDeliveryPincodeRequest;
import com.e_commerce.eCommerce.dto.response.VendorPincodeResponse;
import com.e_commerce.eCommerce.service.PincodeSevice;
import lombok.AllArgsConstructor;
import org.checkerframework.checker.units.qual.A;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/vendor/u1/v1/")
@AllArgsConstructor
public class VendorPincodeController {
    private final PincodeSevice pincodeSevice;
    @GetMapping("delivery-pincodes")
    public ResponseEntity<ApiResponse<List<VendorPincodeResponse>>> getAllDeliverablePincode(){
        String tenantId= TenantContext.getTenantId();
        List<VendorPincodeResponse> vendorPincodeResponses=pincodeSevice.findAllPincodeForVendor(tenantId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        new ApiResponse<>(
                                true,
                        "Fetched SuccessFully",
                        vendorPincodeResponses
                )
                );
    }
    @PostMapping("delivery-pincodes")
    public ResponseEntity<ApiResponse<?>> saveDeliverablePinoocde(@RequestBody VendorDeliveryPincodeRequest vendorDeliveryPincodeRequest){
        String tenantId=TenantContext.getTenantId();
        String message=pincodeSevice.saveDeliveryPincode(tenantId,vendorDeliveryPincodeRequest);
        return ResponseEntity.status(HttpStatus.OK)
                .body(
                        new ApiResponse<>(
                                true,
                                message,
                                null
                        )
                );
    }
    @PatchMapping("delivery-pincodes/{pincode}/status")
    public ResponseEntity<ApiResponse<?>> togglePincodeStatus(@PathVariable String pincode,@RequestBody PincodeStatusTogglerequest pincodeStatusTogglerequest){
        String tenantId=TenantContext.getTenantId();
        String message=pincodeSevice.updatePincodeStatus(tenantId,pincode,pincodeStatusTogglerequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        new ApiResponse<>(
                                true,
                                message,
                                null
                        )
                );
    }



}
