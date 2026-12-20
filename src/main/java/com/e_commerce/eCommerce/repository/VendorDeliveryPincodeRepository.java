package com.e_commerce.eCommerce.repository;

import com.e_commerce.eCommerce.entity.VendorDeliveryPincode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VendorDeliveryPincodeRepository
        extends JpaRepository<VendorDeliveryPincode, Long> {


    Optional<VendorDeliveryPincode> findByTenantIdAndPincodeAndIsActiveTrue(String tenantId, String pin);
}