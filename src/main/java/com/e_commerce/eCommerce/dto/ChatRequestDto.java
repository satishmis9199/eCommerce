package com.e_commerce.eCommerce.dto;

import jakarta.validation.constraints.NotBlank;

public record ChatRequestDto(

        @NotBlank(message = "message must not be blank")
        String message,
        String conversationId
) {
}
