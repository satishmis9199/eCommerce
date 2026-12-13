package com.e_commerce.eCommerce.event;

import com.e_commerce.eCommerce.enums.ReportType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@AllArgsConstructor
public class ReportAuditEvenets {
    public final String tenantId;
    public Long userid;
    public final ReportType reportType;
    public final String fileType;
    public String remarks;
}
