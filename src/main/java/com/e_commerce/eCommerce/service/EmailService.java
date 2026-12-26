package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.constants.GlobalConstants;
import com.e_commerce.eCommerce.dto.VendorEmailConfigurationDto;
import com.e_commerce.eCommerce.dto.request.EmailRequestDto;
import com.e_commerce.eCommerce.entity.VendorEmailConfiguration;
import com.e_commerce.eCommerce.enums.ReminderType;
import com.e_commerce.eCommerce.repository.VendorEmailConfigurationRepo;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.time.LocalDateTime;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;


@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final TemplateEngine templateEngine;
    private final VendorEmailConfigurationRepo vendorEmailConfigurationRepo;
    private static final String MISS_YOU_TEMPLATE = "email/miss-you-reminder";
    private static final String SPECIAL_OFFER_TEMPLATE = "email/special-offer-reminder";
    private static final String INACTIVE_REMAINDER = "email/special-offer-reminder";
    private static final String SPECIAL_OFFER_DISCOUNT_CODE = "WELCOME15";
    private static final int SPECIAL_OFFER_DISCOUNT_PERCENTAGE = 15;
    @Value("${spring.profiles.active}")
    private String activeProfile;


    public void sendEmail(EmailRequestDto request, VendorEmailConfigurationDto vendorEmailConfigurationDto) {

        try {
            if(activeProfile.equalsIgnoreCase("dev")){
                log.info("Email is Not Trgiggere in en {}",activeProfile);
                return;
            }
            JavaMailSenderImpl mailSender1 = new JavaMailSenderImpl();
            Properties properties = new Properties();
            properties.put("mail.smtp.auth", vendorEmailConfigurationDto.getSmtpAuth());
            properties.put("mail.smtp.starttls.enable", vendorEmailConfigurationDto.getEnableTls());
            properties.put("mail.smtp.connectiontimeout", String.valueOf(vendorEmailConfigurationDto.getConnectionTimeout()));
            properties.put("mail.smtp.timeout", "5000");
            properties.put("mail.smtp.writetimeout", "5000");
            mailSender1.setHost(vendorEmailConfigurationDto.getSmtpHost());
            mailSender1.setPassword(vendorEmailConfigurationDto.getAppPassword());
            mailSender1.setPort(vendorEmailConfigurationDto.getSmtpPort());
            mailSender1.setUsername(vendorEmailConfigurationDto.getEmailAddress());
            mailSender1.setJavaMailProperties(properties);
            MimeMessage message = mailSender1.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    "UTF-8"
            );
            if (vendorEmailConfigurationDto.getDefaultFrom() != null) {
                helper.setFrom(vendorEmailConfigurationDto.getDefaultFrom());
            }

            helper.setTo(request.getTo());
            helper.setSubject(request.getSubject());
            if (vendorEmailConfigurationDto.getDefaultFrom() != null && !vendorEmailConfigurationDto.getDefaultFrom().isEmpty()) {
                helper.setCc(vendorEmailConfigurationDto.getDefaultFrom());
            }
            if (request.getBcc() != null && !request.getBcc().isEmpty()) {
                helper.setBcc(request.getBcc().toArray(new String[0]));
            }

            String body = resolveBody(request);
            boolean html = request.getTemplateName() != null
                    && !request.getTemplateName().isBlank()
                    || request.isHtmlEnabled();

            helper.setText(body, html);

            mailSender1.send(message);
        } catch (MessagingException | MailException ex) {

            log.error(
                    "Failed to send email to {}: {}",
                    request.getTo(),
                    ex.getMessage(),
                    ex
            );

            throw new EmailSendException(
                    "Failed to send email to " + request.getTo(),
                    ex
            );
        }
    }

    @Async
    public void sendEmailAsync(EmailRequestDto request, String tenantId) {

        try {
            VendorEmailConfiguration vendorEmailConfiguration = vendorEmailConfigurationRepo.findActiveEmailConfiguration(tenantId);
            if (vendorEmailConfiguration == null) {
                log.info("No EMail Server Is Mappped for this tenant {}", tenantId);
                return;
            }
            VendorEmailConfigurationDto vendorEmailConfigurationDto = new VendorEmailConfigurationDto();
            vendorEmailConfigurationDto.setEmailAddress(vendorEmailConfiguration.getEmailAddress());
            vendorEmailConfigurationDto.setAppPassword(vendorEmailConfiguration.getAppPassword());
            vendorEmailConfigurationDto.setSmtpHost(vendorEmailConfiguration.getSmtpHost());
            vendorEmailConfigurationDto.setSmtpAuth(vendorEmailConfiguration.getSmtpAuth());
            vendorEmailConfigurationDto.setSmtpPort(vendorEmailConfiguration.getSmtpPort());
            vendorEmailConfigurationDto.setEnableTls(vendorEmailConfiguration.getSmtpTls());
            vendorEmailConfigurationDto.setConnectionTimeout(5000);
            vendorEmailConfigurationDto.setTimeout(5000);
            vendorEmailConfigurationDto.setWriteTimeout(5000);
            vendorEmailConfigurationDto.setDefaultFrom(vendorEmailConfiguration.getDefaultFrom());

            sendEmail(request, vendorEmailConfigurationDto);

        } catch (EmailSendException ex) {

            log.error(
                    "Async email send failed for {}: {}",
                    request.getTo(),
                    ex.getMessage(),
                    ex
            );
        }
    }


    private String resolveBody(EmailRequestDto request) {

        if (request.getTemplateName() != null
                && !request.getTemplateName().isBlank()) {
            Context context = new Context();
            Map<String, Object> variables = request.getTemplateVariables();

            if (variables != null && !variables.isEmpty()) {
                context.setVariables(variables);
            }

            return templateEngine.process(
                    request.getTemplateName(),
                    context
            );
        }

        if (request.isHtmlEnabled()) {

            if (request.getHtml() == null
                    || request.getHtml().isBlank()) {

                throw new IllegalArgumentException(
                        "HTML email body cannot be empty when htmlEnabled=true"
                );
            }

            return request.getHtml();
        }


        if (request.getText() == null
                || request.getText().isBlank()) {

            throw new IllegalArgumentException(
                    "Email text body cannot be empty"
            );
        }

        return request.getText();
    }

    public void sendReminderEmail(String email, String tenantName, ReminderType typeToSend, String subdomain, String tenantId) {

        if (typeToSend == null) {
            log.warn("sendReminderEmail called with null ReminderType for {}, skipping", email);
            return;
        }
        String storeUrl = "https://" + subdomain;
        Map<String, Object> variables = new HashMap<>();
        variables.put("tenantName", tenantName);
        variables.put("email", email);
        variables.put("storeUrl", storeUrl);
        String subject;
        String templateName;

        if (typeToSend == ReminderType.SPECIAL_OFFER) {

            subject = tenantName + " — We miss you! Here's " + SPECIAL_OFFER_DISCOUNT_PERCENTAGE + "% off, just for you";
            templateName = SPECIAL_OFFER_TEMPLATE;
            variables.put("discountCode", SPECIAL_OFFER_DISCOUNT_CODE);
            variables.put("discountPercentage", SPECIAL_OFFER_DISCOUNT_PERCENTAGE);

        } else if (typeToSend == ReminderType.INACTIVE_REMAINDER) {
            templateName = INACTIVE_REMAINDER;
            subject = "We miss you at " + tenantName + " - exciting offers await";
//            variables.put("userName", );
//            variables.put("storeName", tenantName);
//            variables.put("inactiveDays", ChronoUnit.DAYS.between(user.getLastLoginAt(), LocalDateTime.now()));
//            variables.put("loginUrl", baseUrl + "/login");
//            variables.put("currentYear", Year.now().getValue());

        } else {

            subject = "It's been a while — see what's new at " + tenantName;
            templateName = MISS_YOU_TEMPLATE;
        }

        EmailRequestDto request = EmailRequestDto.builder()
                .to(email)
                .subject(subject)
                .templateName(templateName)
                .templateVariables(variables)
                .build();

        sendEmailAsync(request, tenantId);
    }

    public static class EmailSendException extends RuntimeException {

        public EmailSendException(
                String message,
                Throwable cause
        ) {
            super(message, cause);
        }
    }

    public boolean sendReminderEmail(ReminderType typeToSend, JsonArray data) {

        if (typeToSend == null || data == null || data.isEmpty()) {
            log.warn("Reminder type or user data is empty. Skipping.");
            return true;
        }

        String templateName;
        String subjectName;

        switch (typeToSend) {

            case INACTIVE_REMAINDER:
                templateName = GlobalConstants.INACTIVE_LOGIN;
                subjectName = "We miss you at ";
                break;

            default:
                log.warn("Unsupported reminder type: {}", typeToSend);
                return true;
        }

        for (JsonElement element : data) {

            try {

                JsonObject user = element.getAsJsonObject();

                String userName = user.get("userName").getAsString();
                String email = user.get("email").getAsString();
                String tenantId = user.get("tenantId").getAsString();
                String baseUrl = user.get("baseUrl").getAsString();


                LocalDateTime lastLoginAt = LocalDateTime.parse(
                        user.get("lastLoginAt").getAsString()
                );

                String tenantName = user.get("tenantName").getAsString();

                long inactiveDays = ChronoUnit.DAYS.between(
                        lastLoginAt,
                        LocalDateTime.now()
                );
                Map<String, Object> variables = new HashMap<>();

                variables.put("userName", userName);
                variables.put("storeName", tenantName);
                variables.put("inactiveDays",
                        inactiveDays);
                variables.put("loginUrl", baseUrl);
                variables.put("currentYear", Year.now().getValue());

                EmailRequestDto request = EmailRequestDto.builder()
                        .to(email)
                        .subject(subjectName + tenantName
                                + " - exciting offers await")
                        .templateName(templateName)
                        .templateVariables(variables)
                        .build();

                sendEmailAsync(request, tenantId);

                log.info("Reminder email queued successfully for {}", email);


            } catch (Exception e) {

                log.error("Error while processing reminder user: {}", element, e);
            }
        }
        return true;
    }

}