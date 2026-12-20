package com.e_commerce.eCommerce.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PincodeCheckResponse(
        String pincode,
        boolean isDeliverable,
        String city,
        String state,
        Integer estimatedDays,
        String message
) {}