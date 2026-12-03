package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.request.VendorEmailConfigurationRequestDto;
import com.e_commerce.eCommerce.dto.response.VendorEmailConfigurationResponseDto;
import com.e_commerce.eCommerce.entity.Roles;
import com.e_commerce.eCommerce.entity.User;
import com.e_commerce.eCommerce.entity.Vendor;
import com.e_commerce.eCommerce.entity.VendorEmailConfiguration;
import com.e_commerce.eCommerce.enums.EmailConfig;
import com.e_commerce.eCommerce.exception.*;
import com.e_commerce.eCommerce.repository.UserRepos;
import com.e_commerce.eCommerce.repository.VendorEmailConfigurationRepo;
import com.e_commerce.eCommerce.repository.VendorRepository;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

@Service
@AllArgsConstructor
@Slf4j
public class EmailConfigService {
    private final VendorEmailConfigurationRepo vendorEmailConfigurationRepo;
    private final VendorRepository vendorRepository;
    private final UserRepos userRepos;
    public VendorEmailConfigurationResponseDto findVendorEmailConfig(CustomUserDetail userDetail, String tenantId) {
        if(tenantId==null ){
            throw new TenantNoFoundException("Tenant Not Found");
        }
        if(tenantId!= TenantContext.getTenantId()){
            throw new InvalidStateException("Unautorized Access");
        }
      Optional<VendorEmailConfiguration> vendorEmailConfiguration=vendorEmailConfigurationRepo.findByTenantIdAndIsActive(tenantId,true);
        if(vendorEmailConfiguration.isEmpty()){
            throw new EmailConfigDoesNotExistException("Configuration Not Found for this Vendor");
        }
        VendorEmailConfiguration vendorEmailConfiguration1=vendorEmailConfiguration.get();
        VendorEmailConfigurationResponseDto vendorEmailConfigurationResponseDto=VendorEmailConfigurationResponseDto.builder()
                .emailConfig(vendorEmailConfiguration1.getEmailConfig())
                .emailAddress(vendorEmailConfiguration1.getEmailAddress())
                .defaultFrom(vendorEmailConfiguration1.getDefaultFrom())
                .smtpHost(vendorEmailConfiguration1.getSmtpHost())
                .smtpTls(vendorEmailConfiguration1.getSmtpTls())
                .smtpPort(vendorEmailConfiguration1.getSmtpPort())
                .smtpAuth(vendorEmailConfiguration1.getSmtpAuth())
                .hasPassword(true)
                .active(vendorEmailConfiguration1.getIsActive())
                .verified(vendorEmailConfiguration1.getIsVerified())
                .lastVerifiedAt(vendorEmailConfiguration1.getLastVerifiedAt())
                .createdAt(vendorEmailConfiguration1.getCreatedAt())
                .lastVerificationMessage("Verified SuccessFully")
                .updatedAt(vendorEmailConfiguration1.getUpdatedAt())
                .build();
        return vendorEmailConfigurationResponseDto;
    }


    @Transactional
    public void testConnection(String tenantId) {
        VendorEmailConfiguration cfg = vendorEmailConfigurationRepo
                .findByTenantIdAndIsActive(tenantId, true)
                .orElseThrow(() -> new EmailConfigDoesNotExistException("Email configuration not found"));
        log.info("inside a Test Connection of email");
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(cfg.getSmtpHost());
        sender.setPort(cfg.getSmtpPort());
        if (cfg.getSmtpAuth()) {
            sender.setUsername(cfg.getEmailAddress());
            sender.setPassword(cfg.getAppPassword());
        }

        Properties p = sender.getJavaMailProperties();
        p.put("mail.smtp.auth", String.valueOf(cfg.getSmtpAuth()));
        if (cfg.getSmtpPort() == 465) {
            p.put("mail.smtp.ssl.enable", String.valueOf(cfg.getSmtpTls()));
        } else {
            p.put("mail.smtp.starttls.enable", String.valueOf(cfg.getSmtpTls()));
        }
        p.put("mail.smtp.connectiontimeout", "10000");
        p.put("mail.smtp.timeout", "10000");
        p.put("mail.smtp.writetimeout", "10000");

        try {
            sender.testConnection();
            cfg.setIsVerified(true);
            cfg.setLastVerifiedAt(LocalDateTime.now());
            cfg.setLastVerificationmessage("Connection verified successfully");
            vendorEmailConfigurationRepo.save(cfg);
        } catch (AuthenticationFailedException e) {

            fail(cfg, "Authentication failed. Check your email and app password.");
        } catch (MessagingException e) {
            log.warn("SMTP test failed for vendor {}: ", e.getMessage());
            fail(cfg, "Could not connect to " + cfg.getSmtpHost() + ":" + cfg.getSmtpPort()
                    + ". Check the host, port and TLS setting.");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
    private void fail(VendorEmailConfiguration cfg, String msg) {
        cfg.setIsVerified(false);
        cfg.setLastVerificationmessage(msg);
        vendorEmailConfigurationRepo.save(cfg);
        throw new RuntimeException(msg);
    }
    @Transactional
    public void saveVendorEmailConfig(
            VendorEmailConfigurationRequestDto request,
            CustomUserDetail userDetail,
            String tenantId) {
        try {

            if (userDetail == null) {
                throw new InvalidStateException("User Not Found");
            }

            if (tenantId == null || tenantId.isBlank()) {
                throw new TenantNoFoundException("Tenant Not Found");
            }

            if (!Objects.equals(tenantId, TenantContext.getTenantId())) {
                throw new InvalidStateException("Unauthorized Access");
            }
            boolean alreadyActive =
                    vendorEmailConfigurationRepo
                            .findByTenantIdAndIsActive(tenantId, true)
                            .isPresent();

            if (alreadyActive) {
                throw new InvalidStateException(
                        "An active email configuration already exists for this store. " +
                                "Please disable the existing configuration before adding another."
                );
            }
            EmailConfig emailConfig=null;
           Long vendorId =0L;
           if(request.getEmailConfig()==EmailConfig.VENDOR && userDetail.getRole()==Roles.ADMIN){
               emailConfig=EmailConfig.VENDOR;
               Optional<Vendor> vendor  = vendorRepository.findByTenantId(tenantId);
               if(vendor.isEmpty()){
                   throw new vendorNotFoundException("Vendor Does Not Found");
               }
               vendorId=vendor.get().getId();

           } else if (request.getEmailConfig()==EmailConfig.APPLICATION && userDetail.getRole()==Roles.SUPER_ADMIN) {
               emailConfig=EmailConfig.APPLICATION;

           }else{
               throw new UnauthorizedException("You do not have aa Sufficient Access ");
           }
            VendorEmailConfiguration configuration =
                    VendorEmailConfiguration.builder()
                            .tenantId(tenantId)
                            .emailConfig(emailConfig)
                            .vendorId(vendorId)
                            .emailAddress(request.getEmailAddress())
                            .defaultFrom(request.getDefaultFrom())
                            .smtpHost(request.getSmtpHost())
                            .smtpPort(request.getSmtpPort())
                            .smtpAuth(request.getSmtpAuth())
                            .smtpTls(request.getSmtpTls())
                            .appPassword(request.getAppPassword())
                            .isVerified(false)
                            .isActive(true)
                            .build();


            vendorEmailConfigurationRepo.save(configuration);

            log.info("Email configuration saved successfully for tenant: {}", tenantId);

            log.info("========== SAVE EMAIL CONFIG COMPLETED ==========");

        } catch (InvalidStateException | TenantNoFoundException ex) {

            log.warn("Email configuration save failed: {}", ex.getMessage());
            throw ex;

        } catch (Exception ex) {

            log.error("Unexpected error while saving email configuration for tenant: {}",
                    tenantId, ex);

            throw ex;
        }
    }


    @Transactional
    public void updateVendorEmailConfig(
            VendorEmailConfigurationRequestDto request,
            CustomUserDetail userDetail,
            String tenantId) {

        log.info("========== UPDATE EMAIL CONFIG STARTED ==========");

        try {
            if (userDetail == null) {
                throw new InvalidStateException("User Not Found");
            }

            if (tenantId == null || tenantId.isBlank()) {
                throw new TenantNoFoundException("Tenant Not Found");
            }

            if (!Objects.equals(tenantId, TenantContext.getTenantId())) {
                throw new InvalidStateException("Unauthorized Access");
            }

            VendorEmailConfiguration configuration =
                    vendorEmailConfigurationRepo
                            .findByTenantIdAndIsActive(tenantId, true)
                            .orElseThrow(() ->
                                    new EmailConfigDoesNotExistException(
                                            "Email Configuration Not Found"
                                    )
                            );

            log.info("Existing email configuration found. ID: {}",
                    configuration.getId());

            configuration.setEmailConfig(request.getEmailConfig());
            configuration.setEmailAddress(request.getEmailAddress());
            configuration.setDefaultFrom(request.getDefaultFrom());
            configuration.setSmtpHost(request.getSmtpHost());
            configuration.setSmtpPort(request.getSmtpPort());
            configuration.setSmtpAuth(request.getSmtpAuth());
            configuration.setSmtpTls(request.getSmtpTls());

            if (request.getAppPassword() != null
                    && !request.getAppPassword().isBlank()) {

                configuration.setAppPassword(request.getAppPassword());
            }
            configuration.setIsVerified(false);

            vendorEmailConfigurationRepo.save(configuration);

            log.info("Email configuration updated successfully for tenant: {}",
                    tenantId);

            log.info("========== UPDATE EMAIL CONFIG COMPLETED ==========");

        } catch (EmailConfigDoesNotExistException |
                 TenantNoFoundException |
                 InvalidStateException ex) {

            log.warn("Email configuration update failed: {}", ex.getMessage());
            throw ex;

        } catch (Exception ex) {

            log.error("Unexpected error while updating email configuration. Tenant: {}",
                    tenantId, ex);

            throw ex;
        }
    }

    public String disableConfig(CustomUserDetail userDetail, Map<String,Boolean> status) {
        log.info("Inside Disable Config");
        if(userDetail==null){
            log.info("User Null In disable Config");
            throw new InvalidStateException("User is Null");
        }
        if(status==null){
            log.info("Status Null In disable Config");
            throw new InvalidStateException("Status Is Empty");
        }
        Optional <User> user=userRepos.findByIdAndActive(userDetail.getId(),true);
        if(user.isEmpty()){
            log.info("User Null In disable Config");
            throw new UsernameNotFoundException("User Does Not Exist");
        }
        if(user.get().getRole()!= Roles.ADMIN){
            throw new AccessDeniedException("Unauthorized Access");
        }
        Optional <VendorEmailConfiguration> vendorEmailConfiguration=vendorEmailConfigurationRepo.findByTenantIdAndIsActive(TenantContext.getTenantId(),true);
        if ((vendorEmailConfiguration.isEmpty())){
            throw new RuntimeException("No Active Config To Disable");
        }
        VendorEmailConfiguration vendorEmailConfiguration1=vendorEmailConfiguration.get();
        if(status.get("active")==true){
            vendorEmailConfiguration1.setIsActive(true);
        }else{
            vendorEmailConfiguration1.setIsActive(false);
        }

        vendorEmailConfiguration1.setUpdatedAt(LocalDateTime.now());
        vendorEmailConfigurationRepo.save(vendorEmailConfiguration1);
        return "Disabled SuccessFully";
    }



    @Transactional
    public String disableConfigAdmin(
            CustomUserDetail userDetail,
            Map<String, String> status) {

        log.info("Inside Disable Config Admin");

        if (userDetail == null) {
            throw new InvalidStateException("User is Null");
        }

        if (status == null || status.isEmpty()) {
            throw new InvalidStateException("Status Is Empty");
        }

        Optional<User> userOptional =
                userRepos.findByIdAndActive(userDetail.getId(), true);

        if (userOptional.isEmpty()) {
            throw new UsernameNotFoundException("User Does Not Exist");
        }

        User user = userOptional.get();

        String emailConfig = status.getOrDefault("emailConfig", "");

        String activeStatus = status.get("active");

        if (activeStatus == null ||
                (!activeStatus.equalsIgnoreCase("true")
                        && !activeStatus.equalsIgnoreCase("false"))) {
            throw new InvalidStateException("Invalid Active Status");
        }


        if (!user.getRole().equals(Roles.SUPER_ADMIN)
                ) {
            throw new AccessDeniedException("Unauthorized Access");
        }

        String tenantId = TenantContext.getTenantId();

        if (tenantId == null || tenantId.isBlank()) {
            throw new TenantNoFoundException("Tenant Not Found");
        }

        boolean active = Boolean.parseBoolean(activeStatus);

        Optional<VendorEmailConfiguration> configOptional =
                vendorEmailConfigurationRepo
                        .findByTenantIdAndIsActive(tenantId, true);

        if (configOptional.isEmpty()) {

            if (active) {
                throw new InvalidStateException(
                        "No existing active configuration found"
                );
            }

            return "No Active Email Configuration Found";
        }

        VendorEmailConfiguration config = configOptional.get();

        config.setIsActive(active);
        config.setUpdatedAt(LocalDateTime.now());

        vendorEmailConfigurationRepo.save(config);

        return active
                ? "Email Configuration Enabled Successfully"
                : "Email Configuration Disabled Successfully";
    }

}
