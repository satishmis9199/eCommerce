package com.e_commerce.eCommerce.entity;

import com.e_commerce.eCommerce.enums.EmailConfig;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "vendor_email_configuration",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_vendor_email_config",
                        columnNames = {"tenant_id", "vendor_id"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VendorEmailConfiguration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "vendor_id", nullable = false)
    private Long vendorId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, name = "email_config_type")
    private EmailConfig emailConfig;

    @Column(name = "email_address", nullable = false)
    private String emailAddress;

    @Column(name = "app_password", nullable = false, length = 255)
    private String appPassword;
    @Column(name = "default_from", nullable = true, length = 255)
    private String defaultFrom;
    @Column(name = "last_verification_message", nullable = true, length = 255)
    private String lastVerificationmessage;


    @Column(name = "smtp_host", nullable = false)
    private String smtpHost;

    @Column(name = "smtp_port", nullable = false)
    private Integer smtpPort;

    @Column(name = "smtp_auth")
    private Boolean smtpAuth = true;

    @Column(name = "smtp_tls")
    private Boolean smtpTls = true;

    @Column(name = "is_verified")
    private Boolean isVerified = false;

    @Column(name = "is_active")
    private Boolean isActive = true;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
    @Column(name="last_verified_at",nullable = true)
    private LocalDateTime lastVerifiedAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}