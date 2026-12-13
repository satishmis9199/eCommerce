package com.e_commerce.eCommerce.ServiceImplementataion;

import com.e_commerce.eCommerce.enums.ReportType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service

public interface ReportAudit {
    @Async
    public void saveReportAudit(String tenantId, Long userId, ReportType reportType,String fileType,String remarks);

}
