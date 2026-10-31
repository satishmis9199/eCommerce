package com.e_commerce.eCommerce;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Component
@SuppressWarnings("resource")
@Slf4j
public class CartLockManager {

    private final ConcurrentHashMap<String, ReentrantLock> locks =
            new ConcurrentHashMap<>();

    public ReentrantLock getLock(String tenantId, Long vendorId, Long userId) {
        log.info("Accquiring a Lock");
        String key = tenantId + "_" + vendorId + "_" + userId;

        return locks.computeIfAbsent(
                key,
                k -> new ReentrantLock()
        );
    }
}