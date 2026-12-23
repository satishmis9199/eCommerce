package com.e_commerce.eCommerce.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@AllArgsConstructor
@Builder

public class VendorPincodeResponse {
    private String pincode;
    private String city ;
    private String state;
    private Integer estimatedDays;
    private BigDecimal deliveryCharge;
    @JsonProperty("isActive")
    private boolean isActive;
}
