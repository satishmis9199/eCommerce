package com.e_commerce.eCommerce.scheduler;

import com.e_commerce.eCommerce.constants.GlobalConstants;
import com.e_commerce.eCommerce.entity.*;
import com.e_commerce.eCommerce.enums.ReminderType;
import com.e_commerce.eCommerce.repository.EmailSubscriberRepository;
import com.e_commerce.eCommerce.repository.OrderRepository;
import com.e_commerce.eCommerce.repository.UserRepos;
import com.e_commerce.eCommerce.repository.VendorRepository;
import com.e_commerce.eCommerce.service.AuditLogService;
import com.e_commerce.eCommerce.service.EmailService;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.webmvc.autoconfigure.WebMvcProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
@Profile("prod")
@RequiredArgsConstructor
public class NewsletterReminderScheduler {
    private final AtomicBoolean locks=new AtomicBoolean(false);

    private final EmailSubscriberRepository newsletterSubscriberRepository;
    private final UserRepos userrepository;
    private final EmailService reminderEmailService;
    private final VendorRepository vendorRepository;
    private final AuditLogService auditLogService;

    private static final int MIN_GAP_BETWEEN_REMINDERS_DAYS = 5;


    @Scheduled(cron = "0 0 10 */5 * *", zone = "Asia/Kolkata")    public void runInactiveSubscriberReminders() {
        if (!locks.compareAndSet(false, true)) {
            log.info("Previous Job Is Still Executing");
            return;
        }
        try {
            log.info("User Json Array {}",picUserLoginTime());
            log.info("Job Started");
            log.info("Newsletter reminder job started");
            List<String> tenantIds = newsletterSubscriberRepository.findAllTenantIdsWithActiveSubscribers();
            for (String tenantId : tenantIds) {
                processTenant(tenantId);
            }
            log.info("Newsletter reminder job finished");
        }finally {
            locks.set(false
            );
        }
    }
    private void processTenant(String tenantId) {

        ArrayList<EmailSubscriber> emailSubscribers=new ArrayList<>();
        List<EmailSubscriber> subscribers =
                newsletterSubscriberRepository.findByTenantIdAndSubscribedTrue(tenantId);
        Optional<Vendor> v2=vendorRepository.findByTenantId(tenantId);
        if(v2.isEmpty()){
            throw new RuntimeException("Vendor Not Found");
        }
        Vendor vendor=v2.get();
        String tenantName = vendor.getStoreName();
        for(EmailSubscriber emailSubscriber:subscribers){
            emailSubscribers.add(emailSubscriber);
                if(emailSubscribers.size()== GlobalConstants.BatchSize){
                    evaluateAndSend(tenantId, tenantName, emailSubscribers);
                    emailSubscribers.clear();

                }
        }
        if(!emailSubscribers.isEmpty()){
            evaluateAndSend(tenantId, tenantName, emailSubscribers);

        }
    }

    private void evaluateAndSend(String tenantId, String tenantName, List<EmailSubscriber> subscribers) {
        String remarks = "";
        try {

            Optional<Vendor> v2 = vendorRepository.findByTenantId(tenantId);
            if (v2.isEmpty()) {
                remarks += "Vendor Not Found";
                throw new RuntimeException("Vendor Not Found");
            }
            Vendor vendor = v2.get();
            for (EmailSubscriber subscriber :subscribers) {
                if (!canSendReminderNow(subscriber)) {
                    remarks += "Remainder mail cannot be Send to " + subscriber.getEmail();
                    continue;
                }
                ReminderType typeToSend = ReminderType.MISS_YOU;
                if (typeToSend == null) {
                    remarks += "Remainder Type Is Null";
                    return;
                }
                reminderEmailService.sendReminderEmail(subscriber.getEmail(), tenantName, typeToSend, vendor.getSubDomain(), tenantId);
                subscriber.setLastReminderSentAt(LocalDateTime.now());
                subscriber.setLastReminderType(typeToSend);
                newsletterSubscriberRepository.save(subscriber);
                remarks = " Remainder Sent SuccessFully " + subscriber.getEmail();
            }
        } finally {
            if (!remarks.isBlank() || remarks.isEmpty()) {
                auditLogService.saveAudit(
                        -1L,
                        "Mail reminder",
                        remarks.toString(),
                        -1L
                );
            }

        }
    }
    private JsonArray picUserLoginTime(){
        JsonArray usrArray=new JsonArray();
        List<User> users=userrepository.findAll();
        if(users.isEmpty()){
            throw new RuntimeException("No User Exist");
        }
        for(User user1:users){
            if (user1.getRole() == Roles.USER &&
                    user1.getLastLoginTime() != null &&
                    user1.getLastLoginTime().isBefore(LocalDateTime.now().minusDays(3))) {
                JsonObject userObj=new JsonObject();
                userObj.addProperty("email",user1.getEmail().trim());
                userObj.addProperty("tenantId",user1.getTenantId());
                userObj.addProperty("isActive",user1.getActive());

                usrArray.add(userObj);
            }
        }
        return usrArray;
    }
    private boolean canSendReminderNow(EmailSubscriber subscriber) {

        if (subscriber.getLastReminderSentAt() == null) {
            return true;
        }
        long daysSinceLastReminder =
                java.time.Duration.between(subscriber.getLastReminderSentAt(), LocalDateTime.now()).toDays();
        return daysSinceLastReminder >= MIN_GAP_BETWEEN_REMINDERS_DAYS;
    }
}