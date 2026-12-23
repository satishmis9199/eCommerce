package com.e_commerce.eCommerce.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@AllArgsConstructor
@Getter

@NoArgsConstructor

public class PincodeStatusTogglerequest {
    @NotNull(message = "Staus is required")
    @JsonProperty("isActive")
    private boolean isActive;

}
