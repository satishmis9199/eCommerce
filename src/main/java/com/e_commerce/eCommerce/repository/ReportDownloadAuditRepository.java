package com.e_commerce.eCommerce.repository;

import com.e_commerce.eCommerce.dto.response.ReportDownloadAuditDTO;
import com.e_commerce.eCommerce.entity.ReportDownloadAudit;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReportDownloadAuditRepository
        extends JpaRepository<ReportDownloadAudit, Long> {

    @Query("""
        SELECT new com.e_commerce.eCommerce.dto.response.ReportDownloadAuditDTO(
            u.firstName,

            CASE
                WHEN r.reportType = com.e_commerce.eCommerce.enums.ReportType.SALES_REPORT
                    THEN 'Sales Report has been downloaded'

                WHEN r.reportType = com.e_commerce.eCommerce.enums.ReportType.TEMPLATE
                    THEN 'Template has been downloaded'

                ELSE 'Report has been downloaded'
            END,

            r.createdAt,
            r.fileFormat
        )

        FROM ReportDownloadAudit r

        LEFT JOIN User u ON u.id = r.actionBy

        WHERE r.tenantId = :tenantId

    """)
    Page<ReportDownloadAuditDTO> findAllByTenaant(
            @Param("tenantId") String tenantId,
            Pageable pageable
    );
}