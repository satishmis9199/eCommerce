
package com.e_commerce.eCommerce.service;

import com.github.benmanes.caffeine.cache.Cache;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Slf4j
@Service
public class VendorOtpCacheService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final Cache<String, String> vendorOtpCache;

    public VendorOtpCacheService(
            @Qualifier("vendorOtpCache")
            Cache<String, String> vendorOtpCache
    ) {
        this.vendorOtpCache = vendorOtpCache;

        log.info("VendorOtpCacheService initialized successfully");
    }

    private String getKey(String tenantId, String sessionId) {
        return tenantId + ":" + sessionId;
    }

    // Save OTP hash
    public void saveOtp(
            String tenantId,
            String sessionId,
            String otpHash
    ) {
        vendorOtpCache.put(
                getKey(tenantId, sessionId),
                otpHash
        );

        log.info(
                "Vendor OTP saved successfully. TenantId: {}, SessionId: {}",
                tenantId,
                sessionId
        );
    }

    public String getOtp(
            String tenantId,
            String sessionId
    ) {
        String otpHash = vendorOtpCache.getIfPresent(
                getKey(tenantId, sessionId)
        );

        if (otpHash == null) {
            log.warn(
                    "Vendor OTP not found or expired. TenantId: {}, SessionId: {}",
                    tenantId,
                    sessionId
            );
            return null;
        }

        log.info(
                "Vendor OTP retrieved successfully. TenantId: {}, SessionId: {}",
                tenantId,
                sessionId
        );

        return otpHash;
    }

    public void deleteOtp(
            String tenantId,
            String sessionId
    ) {
        vendorOtpCache.invalidate(
                getKey(tenantId, sessionId)
        );

        log.info(
                "Vendor OTP removed from cache. TenantId: {}, SessionId: {}",
                tenantId,
                sessionId
        );
    }

    public String generateOtp() {

        String otp = String.format(
                "%06d",
                SECURE_RANDOM.nextInt(1_000_000)
        );

        log.info("6-digit vendor OTP generated successfully");

        return otp;
    }
}
