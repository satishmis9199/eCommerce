package com.e_commerce.eCommerce.dto;

import lombok.Data;

@Data
public class VendorEmailConfigurationDto {

    private String emailAddress;
    private String appPassword;
    private String smtpHost;
    private Integer smtpPort;
    private String defaultFrom;

    private Boolean smtpAuth;
    private Boolean enableTls;

    private Integer connectionTimeout;
    private Integer timeout;
    private Integer writeTimeout;
}