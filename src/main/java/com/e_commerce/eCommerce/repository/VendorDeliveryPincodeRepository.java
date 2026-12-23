package com.e_commerce.eCommerce.repository;

import com.e_commerce.eCommerce.dto.response.VendorPincodeResponse;
import com.e_commerce.eCommerce.entity.VendorDeliveryPincode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface VendorDeliveryPincodeRepository
        extends JpaRepository<VendorDeliveryPincode, Long> {


    Optional<VendorDeliveryPincode> findByTenantIdAndPincodeAndIsActiveTrue(String tenantId, String pin);

    @Query("""
            SELECT v.pincode 
            from VendorDeliveryPincode v WHERE v.tenantId =:tenantId AND 
            v.isActive=true
            """)
    Set<String> findAllActivePincode(@Param("tenantId") String tenantId);

    @Query("""
            SELECT new com.e_commerce.eCommerce.dto.response.VendorPincodeResponse(
            v.pincode,
            v.city,
            v.state,
            v.estimatedDays,
            v.deliveryCharge,
            v.isActive
            ) FROM VendorDeliveryPincode v WHERE v.tenantId =:tenantID
            
            """)
    List<VendorPincodeResponse> findAllVendorPincode(@Param("tenantID") String tenantId);


    VendorDeliveryPincode findByTenantIdAndPincode(String tennantId,String Pincode);

    boolean existsByTenantIdAndPincode(String tenantId, @NotBlank(message = "Pincode is required") @Pattern(regexp = "^[1-9][0-9]{5}$", message = "Invalid 6-digit pincode") String pincode);

    boolean existsByTenantIdAndIsActive(String tenantId, Boolean isActive);
    @Query("""
        SELECT COUNT(v) FROM VendorDeliveryPincode v
        WHERE v.tenantId = :tenantId AND v.isActive = true
        """)
    long countActiveByTenantId(@Param("tenantId") String tenantId);
}