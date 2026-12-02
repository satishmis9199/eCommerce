package com.e_commerce.eCommerce.dto.response;

import com.e_commerce.eCommerce.enums.EmailConfig;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VendorEmailConfigurationResponseDto {

    private EmailConfig emailConfig;

    private String emailAddress;

    private String defaultFrom;

    private String smtpHost;

    private Integer smtpPort;

    private Boolean smtpAuth;

    private Boolean smtpTls;

    private Boolean hasPassword;

    private Boolean verified;

    private Boolean active;

    private LocalDateTime lastVerifiedAt;

    private String lastVerificationMessage;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}