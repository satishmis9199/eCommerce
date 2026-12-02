package com.e_commerce.eCommerce.repository;

import com.e_commerce.eCommerce.entity.VendorEmailConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface VendorEmailConfigurationRepo extends JpaRepository<VendorEmailConfiguration,Long> {


    @Query(value = """
            SELECT *
            FROM vendor_email_configuration
            WHERE tenant_id = :tenantId
              AND is_active = 1
            LIMIT 1
            """, nativeQuery = true)
    VendorEmailConfiguration findActiveEmailConfiguration(
            @Param("tenantId") String tenantId
    );

    Optional<VendorEmailConfiguration> findByTenantIdAndIsActive(String tenantId, boolean b);
}
