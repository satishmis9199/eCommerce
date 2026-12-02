package com.e_commerce.eCommerce.dto.request;

import com.e_commerce.eCommerce.enums.EmailConfig;
import lombok.Data;

@Data
public class VendorEmailConfigurationRequestDto {

    private EmailConfig emailConfig;
    private String emailAddress;
    private String defaultFrom;
    private String smtpHost;
    private Integer smtpPort;
    private Boolean smtpAuth;
    private Boolean smtpTls;
    private String appPassword;
}