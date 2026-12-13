package com.e_commerce.eCommerce.event;

import com.e_commerce.eCommerce.ServiceImplementataion.ReportAudit;

import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReportEvenetListener {
    private final ReportAudit reportAudit;
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void reportAuditSave(
            ReportAuditEvenet event) {
        log.info("Saving a Audit for Report using a evenetListenenrr");
        reportAudit.saveReportAudit(event.getTenantId(),event.getUserid(),event.getReportType(),event.getFileType(),event.getRemarks());
    }


    @EventListener
    public void reportAuditSaveEvent(
            ReportAuditEvenets event) {
        log.info("Saving a Audit for Report using a evenetListenenrr");
        reportAudit.saveReportAudit(event.getTenantId(),event.getUserid(),event.getReportType(),event.getFileType(),event.fileType);
    }
}
