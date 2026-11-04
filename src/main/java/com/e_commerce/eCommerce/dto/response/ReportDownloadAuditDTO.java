package com.e_commerce.eCommerce.dto.response;

import com.e_commerce.eCommerce.enums.ReportType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
public class ReportDownloadAuditDTO {

    private String actionBy;

    private String message;

    private LocalDateTime createdAt;

    private String fileFormat;
}