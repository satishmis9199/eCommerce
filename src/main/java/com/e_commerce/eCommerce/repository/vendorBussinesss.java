package com.e_commerce.eCommerce.repository;

import com.e_commerce.eCommerce.entity.VendorBusiness;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.security.core.parameters.P;

public interface vendorBussinesss extends JpaRepository<VendorBusiness, Long> {
     VendorBusiness findByVendorId(Long vendorId);



     @Query("""
             SELECT v.businessCategory from VendorBusiness v where v.tenant_Id = :tenantId
             """)
     String findBussinesscategory(@Param("tenantId") String tenantId);
}
