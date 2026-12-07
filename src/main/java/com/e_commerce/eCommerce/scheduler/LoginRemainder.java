
package com.e_commerce.eCommerce.scheduler;

import com.e_commerce.eCommerce.constants.GlobalConstants;
import com.e_commerce.eCommerce.entity.Roles;
import com.e_commerce.eCommerce.entity.User;
import com.e_commerce.eCommerce.entity.Vendor;
import com.e_commerce.eCommerce.exception.vendorNotFoundException;
import com.e_commerce.eCommerce.repository.UserRepos;
import com.e_commerce.eCommerce.repository.VendorRepository;
import com.e_commerce.eCommerce.service.AuditLogService;
import com.e_commerce.eCommerce.service.EmailService;
import com.e_commerce.eCommerce.service.ReminderTrackingService;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.e_commerce.eCommerce.enums.ReminderType.INACTIVE_REMAINDER;

@Slf4j
@AllArgsConstructor
@Component
public class LoginRemainder {
    private final UserRepos userrepository;
    private final EmailService reminderEmailService;
    private final VendorRepository vendorRepository;
    private final AuditLogService auditLogService;
    private final ReminderTrackingService reminderTrackingService;

    private static final AtomicBoolean locks = new AtomicBoolean(false);

    @Scheduled(cron = "0 03 23 * * *", zone = "Asia/Kolkata")
    public void runInactiveSubscriberReminders() {
        if (!locks.compareAndSet(false, true)) {
            return;
        }
        JsonArray logindata = null;
        try {
            logindata = picUserLoginTime();
            if (logindata.isEmpty()) {
                return;
            }
            reminderEmailService.sendReminderEmail(
                    INACTIVE_REMAINDER,
                    logindata
            );
        } catch (Exception e) {
            log.error("Error occurred during inactive reminder scheduler execution", e);
        } finally {
            if (logindata != null) {
                auditLogService.saveAudit(
                        -1L,
                        "Login Mail reminder",
                        logindata.toString(),
                        -1L
                );
                reminderTrackingService.saveLastLoginTime(logindata);
            }
            locks.set(false);
        }
    }


    private JsonArray picUserLoginTime() {
        JsonArray usrArray = new JsonArray();
        List<User> users = userrepository.findAll();
        if (users.isEmpty()) {
            throw new RuntimeException("No User Exist");
        }
        HashMap<String, Map<String, String>> vendorBaseUrl =
                findVendorBaseUrlMap();
        Set<Long> eligibleForReminder = findEligibleMap(users);
        for (User user1 : users) {
            if (user1.getRole() != Roles.USER) {
                continue;
            }
            if (!eligibleForReminder.contains(user1.getId())) {
                continue;
            }
            if (user1.getLastLoginTime() == null) {
                continue;
            }
            LocalDateTime inactiveThreshold = LocalDateTime.now().minusDays(3);
            if (!user1.getLastLoginTime().isBefore(inactiveThreshold)) {
                continue;
            }
            Map<String, String> tenantInfoMap =
                    vendorBaseUrl.get(user1.getTenantId());

            if (tenantInfoMap == null) {
                continue;
            }
            String baseUrl = tenantInfoMap.get("subDomain");
            String tenantName = tenantInfoMap.get("tenantName");
            JsonObject userObj = new JsonObject();
            userObj.addProperty("userId",user1.getId());
            userObj.addProperty("userName", user1.getFirstName().trim());
            userObj.addProperty("email", user1.getEmail().trim());
            userObj.addProperty("tenantId", user1.getTenantId());
            userObj.addProperty("tenantName", tenantName);
            userObj.addProperty("isActive", user1.getActive());
            userObj.addProperty(
                    "lastLoginAt",
                    String.valueOf(user1.getLastLoginTime())
            );
            userObj.addProperty("baseUrl", baseUrl);
            usrArray.add(userObj);
        }
        return usrArray;
    }

    private HashMap<String, Map<String, String>> findVendorBaseUrlMap() {
        List<Vendor> vendors = vendorRepository.findAll();
        if (vendors.isEmpty()) {
            throw new vendorNotFoundException("No active vendor found");
        }
        HashMap<String, Map<String, String>> vendorUrlMap = new HashMap<>();
        for (Vendor vendor : vendors) {
            Map<String, String> vendorDetails = new HashMap<>();
            vendorDetails.put("subDomain", vendor.getSubDomain());
            vendorDetails.put("tenantName", vendor.getBussinessName());
            vendorUrlMap.put(
                    vendor.getTenantId(),
                    vendorDetails
            );
        }
        return vendorUrlMap;
    }

    private Set<Long> findEligibleMap(List<User> u1) {
        Set<Long> eligibleUsers = new HashSet<>();
        for (User user : u1) {
            boolean isValid = canSendReminderNow(
                    user.getLastRemainderAt()
            );
            if (isValid) {
                eligibleUsers.add(user.getId());
            }
        }
        return eligibleUsers;
    }


    private boolean canSendReminderNow(LocalDateTime lastReminderSentAt) {
        if (lastReminderSentAt == null) {
            return true;
        }
        long daysSinceLastReminder=Duration.between(lastReminderSentAt,LocalDateTime.now()).toDays();
        return daysSinceLastReminder >=
                GlobalConstants.MIN_GAP_BETWEEN_REMINDERS_DAYS;
    }
}
