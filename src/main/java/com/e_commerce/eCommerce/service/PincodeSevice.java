package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.dto.request.PincodeStatusTogglerequest;
import com.e_commerce.eCommerce.dto.request.VendorDeliveryPincodeRequest;
import com.e_commerce.eCommerce.dto.response.VendorPincodeResponse;
import com.e_commerce.eCommerce.entity.Vendor;
import com.e_commerce.eCommerce.entity.VendorDeliveryPincode;
import com.e_commerce.eCommerce.exception.vendorNotFoundException;
import com.e_commerce.eCommerce.repository.VendorDeliveryPincodeRepository;
import com.e_commerce.eCommerce.repository.VendorRepository;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import java.util.*;

@Service
@AllArgsConstructor
@Slf4j
public class PincodeSevice {
    private final VendorRepository vendorRepository;
    private VendorDeliveryPincodeRepository vendorDeliveryPincodeRepository;
    public boolean isVenodorSpecificDelivery(String tenantId){
        if(tenantId.isBlank()){
            throw new vendorNotFoundException("Vendor Does Not exist");
        }
        boolean isPincode=vendorRepository.vendorEnabledDelivery(tenantId);
        log.info("----------IsPincode enabled for vendor-------"+isPincode);
        return isPincode;


    }
    public Set<String> getAllDeliverablePincode(String Tenantid){
        Set<String> deliverablePincode=new HashSet<>();
        if(Tenantid.isBlank()){
            throw new vendorNotFoundException("Vendor Does Not exist");
        }
        deliverablePincode=vendorDeliveryPincodeRepository.findAllActivePincode(Tenantid);
        return deliverablePincode;
    }

    public List<VendorPincodeResponse> findAllPincodeForVendor(String tenantId) {
        if(tenantId.isBlank()){
            throw new vendorNotFoundException("Vendor Does Not exist");
        }
        List<VendorPincodeResponse> vendorPincodeResponses=vendorDeliveryPincodeRepository.findAllVendorPincode(tenantId);
        return vendorPincodeResponses;
    }

    public boolean isAnyValidPincode(String tenantId) {
        if(tenantId.isBlank()){
            throw new vendorNotFoundException("Vendor Does Not exist");
        }
        return vendorDeliveryPincodeRepository.existsByTenantIdAndIsActive(tenantId,true);
    }

    public String saveDeliveryPincode(String tenantId, VendorDeliveryPincodeRequest request) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new vendorNotFoundException("Vendor Does Not exist");
        }
        if (request == null || request.getPincode() == null || request.getPincode().isBlank()) {
            throw new IllegalArgumentException("Pincode details are required");
        }
        if (vendorDeliveryPincodeRepository.existsByTenantIdAndPincode(tenantId, request.getPincode())) {
            throw new IllegalArgumentException("Pincode " + request.getPincode() + " already exists for this vendor");
        }
        Vendor vendor=findVendorByTenantid(tenantId);
        VendorDeliveryPincode entity = new VendorDeliveryPincode();
        entity.setTenantId(tenantId);
        entity.setVendorId(vendor.getId());
        entity.setPincode(request.getPincode().trim());
        entity.setCity(request.getCity().trim());
        entity.setState(request.getState().trim());
        entity.setDeliveryCharge(request.getDeliveryCharge());
        entity.setEstimatedDays(request.getEstimatedDays());
        entity.setIsActive(request.getIsActive() != null ? request.getIsActive() : true);
        vendorDeliveryPincodeRepository.save(entity);
        return "Delivery pincode saved successfully";
    }
    public Vendor findVendorByTenantid(String tenantid){
        if (tenantid == null || tenantid.isBlank()) {
            throw new vendorNotFoundException("Vendor Does Not exist");
        }
        Optional<Vendor> vendor=vendorRepository.findByTenantId(tenantid);
        if(vendor.isEmpty()){
            throw new vendorNotFoundException("vendor Does not exist");
        }
        return vendor.get();
    }
    public String updatePincodeStatus(String tenantid, String pincode, PincodeStatusTogglerequest request) {
        String message="";
        if (tenantid == null || tenantid.isBlank()) {
            throw new vendorNotFoundException("Vendor Does Not exist");
        }
        Vendor vendor=findVendorByTenantid(tenantid);
        if (request == null || pincode == null || pincode.isBlank()) {
            throw new IllegalArgumentException("Pincode is required");
        }

        VendorDeliveryPincode entity = vendorDeliveryPincodeRepository
                .findByTenantIdAndPincode(tenantid, pincode.trim());

        if (entity == null) {
            throw new IllegalArgumentException("Pincode not found for this vendor");
        }

        boolean newStatus = Boolean.TRUE.equals(request.isActive());
        long count=vendorDeliveryPincodeRepository.countActiveByTenantId(tenantid);
        if (!newStatus && count == 1 && vendor.isPincodeDeliverable()) {
            throw new RuntimeException("At least one active pincode is required while Pincode Delivery is enabled.");
        }
        entity.setIsActive(newStatus);
        VendorDeliveryPincode saved = vendorDeliveryPincodeRepository.save(entity);
        return newStatus ? "Pincode enabled successfully" : "Pincode disabled successfully";
    }
}
