package com.e_commerce.eCommerce.entity;

import com.e_commerce.eCommerce.enums.ReportType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "report_audit_download")
@Getter
@Setter
public class ReportDownloadAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @Column(nullable = false)
    private String tenantId;

    @Column(nullable = false)
    private Long actionBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReportType reportType;
    @Column(name = "remarks")
    private String remarks;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    private String fileFormat;

    @PrePersist
    public void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}