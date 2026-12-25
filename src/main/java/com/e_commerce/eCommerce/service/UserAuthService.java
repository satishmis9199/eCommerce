
package com.e_commerce.eCommerce.service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import com.e_commerce.eCommerce.dto.request.NotificationPreferencesRequestDto;
import com.e_commerce.eCommerce.dto.request.UserProfileUpdateRequest;
import com.e_commerce.eCommerce.dto.response.NotificationPreferencesDTO;
import com.e_commerce.eCommerce.dto.response.UserProfileUpdateResponse;
import com.e_commerce.eCommerce.enums.NotificationType;
import com.e_commerce.eCommerce.event.VendorNotificationEvent;
import com.e_commerce.eCommerce.exception.TenantNoFoundException;
import com.e_commerce.eCommerce.exception.UnauthorizedException;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.RegisterRequestDTO;
import com.e_commerce.eCommerce.dto.request.EmailRequestDto;
import com.e_commerce.eCommerce.entity.Roles;
import com.e_commerce.eCommerce.entity.User;
import com.e_commerce.eCommerce.entity.Vendor;
import com.e_commerce.eCommerce.repository.UserRepos;
import com.e_commerce.eCommerce.repository.VendorRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private final VendorRepository vendorRepository;
    private final UserRepos userRepos;
    private final PasswordEncoder passwordEncoder;
    private final EmailService service;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;
    private  final String notificationTitle="New User Registered";
    private final EntityManager entityManager;

    public User registerUser(
            RegisterRequestDTO registerRequestDTO,
            String url) {

        if (registerRequestDTO == null) {
            throw new RuntimeException(
                    "Registration data is required."
            );
        }

        String tenantId = TenantContext.getTenantId();

        if (tenantId == null || tenantId.isBlank()) {
            throw new RuntimeException(
                    "Tenant does not exist."
            );
        }

        String email = registerRequestDTO.getEmail();

        if (email == null || email.isBlank()) {
            throw new RuntimeException(
                    "Email is required."
            );
        }

        email = email.trim().toLowerCase();

        Vendor vendor = vendorRepository.findByTenantId(tenantId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Vendor does not exist."
                        )
                );

        Long vendorId = vendor.getId();

        if (vendorId == null) {
            throw new RuntimeException(
                    "Vendor does not exist."
            );
        }

        String googleId = registerRequestDTO.getGoogleId();

        boolean isGoogleUser =
                googleId != null && !googleId.isBlank();

        String authProvider =
                registerRequestDTO.getAuthProvider();

        boolean isGoogleProvider =
                authProvider != null
                        && !authProvider.isBlank()
                        && "GOOGLE".equalsIgnoreCase(authProvider);

        if (isGoogleUser != isGoogleProvider) {
            throw new RuntimeException(
                    "Invalid authentication provider."
            );
        }
        User existingEmail =
                userRepos.findByEmailAndVendorIdAndTenantId(
                        email,
                        vendorId,
                        tenantId
                );

        if (existingEmail != null) {
            throw new RuntimeException(
                    "Email is already registered."
            );
        }
        if (isGoogleUser) {

            Optional<User> existingGoogleUser =
                    userRepos.findByGoogleIdAndTenantId(
                            googleId.trim(),
                            tenantId
                    );

            if (existingGoogleUser.isPresent()) {
                throw new RuntimeException(
                        "Google account is already registered."
                );
            }

        } else {

            String mobileNumber =
                    registerRequestDTO.getMobileNumber();

            if (mobileNumber == null || mobileNumber.isBlank()) {
                throw new RuntimeException(
                        "Mobile number is required."
                );
            }

            User existingMobile =
                    userRepos.findByMobileNumberAndVendorIdAndTenantId(
                            mobileNumber,
                            vendorId,
                            tenantId
                    );

            if (existingMobile != null) {
                throw new RuntimeException(
                        "Mobile number is already registered."
                );
            }

            String password =
                    registerRequestDTO.getPassword();

            if (password == null || password.isBlank()) {
                throw new RuntimeException(
                        "Password is required."
                );
            }
        }
        User user = new User();

        user.setFirstName(
                registerRequestDTO.getFirstName()
        );

        user.setLastName(
                registerRequestDTO.getLastName()
        );

        user.setEmail(email);

        user.setMobileNumber(
                registerRequestDTO.getMobileNumber()
        );

        if (isGoogleUser) {

            user.setPassword(null);
            user.setLastLoginTime(LocalDateTime.now());
            user.setGoogleId(googleId.trim());
            user.setAuthProvider("GOOGLE");

        } else {

            user.setPassword(
                    passwordEncoder.encode(
                            registerRequestDTO.getPassword()
                    )
            );

            user.setGoogleId(null);
            user.setAuthProvider("PASSWORD");
        }

        user.setRole(Roles.USER);

        user.setTenantId(tenantId);

        user.setVendorId(vendorId);

        user.setActive(true);

        user.setEmailVerified(isGoogleUser);

        user.setFailedLoginAttempt(0);

        user.setAccountLocked(false);

        user.setAccountLockedUntil(null);

        LocalDateTime now = LocalDateTime.now();

        user.setCreatedAt(now);

        user.setUpdatedAt(now);

        user.setCreatedBy(
                isGoogleUser
                        ? "GOOGLE"
                        : "SELF_REGISTER"
        );

        user.setUpdatedBy(
                isGoogleUser
                        ? "GOOGLE"
                        : "SELF_REGISTER"
        );

        User savedUser =
                userRepos.save(user);
        try {

            String loginLink =
                    url != null && !url.isBlank()
                            ? "https://" + url
                            : "";

            String name =
                    user.getFirstName();

            if (name == null || name.isBlank()) {
                name = "Customer";
            }

            EmailRequestDto welcomeEmail =
                    EmailRequestDto.builder()
                            .to(user.getEmail())
                            .subject(
                                    "Welcome to "
                                            + vendor.getStoreName()
                                            + " 🎉"
                            )
                            .templateName("welcome")
                            .templateVariables(
                                    Map.of(
                                            "name",
                                            name,
                                            "loginLink",
                                            loginLink,
                                            "supportEmail",
                                            "satishmis9199@gmail.com"
                                    )
                            )
                            .build();
            log.info("Tenant Id "+tenantId);
            service.sendEmailAsync(
                    welcomeEmail,tenantId
            );

        } catch (Exception e) {
            log.error("Error while Register User {} ",e.getMessage());
        }

        notificationService.saveNotification(tenantId,vendorId,-1L, NotificationType.REGISTER_USER, notificationTitle,savedUser.getFirstName()+" has Been Registered");
        eventPublisher.publishEvent(
                VendorNotificationEvent.builder()
                        .tenantId(tenantId)
                        .vendorId(user.getVendorId())
                        .notificationType(NotificationType.NEW_ORDER)
                        .title(notificationTitle)
                        .message(user.getFirstName() +" has logged In ")
                        .build()
        );
        return savedUser;
    }

    @Transactional
    public UserProfileUpdateResponse updateProfile(
            CustomUserDetail userDetail,
            String tenantId,
            UserProfileUpdateRequest request) {

        if (userDetail == null) {
            throw new UnauthorizedException("Please login First");
        }

        if (tenantId == null) {
            throw new TenantNoFoundException("Tenant Does Not exist");
        }

        User user = userRepos.findByTenantIdAndId(
                tenantId, userDetail.getUser().getId());

        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }

        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        if(request.getMobileNumber()!=null && !request.getMobileNumber().isBlank()){
            user.setMobileNumber(request.getMobileNumber());
        }

        user.setUpdatedAt(LocalDateTime.now());
        user.setUpdatedBy(String.valueOf(userDetail.getId()));
        user.setDualAuthentication(request.isDualAuthentication());

        userRepos.saveAndFlush(user);


        return new UserProfileUpdateResponse(
                new UserProfileUpdateResponse.UserResponse(
                        user.getId(),
                        user.getFirstName(),
                        user.getLastName(),
                        user.getEmail(),
                        user.getPhone(),
                        user.getDualAuthentication()
                )
        );
    }

    public NotificationPreferencesDTO getPrefence(
            CustomUserDetail userDetail, String tenantid) {

        Long userId = userDetail.getId();

        User user = userRepos
                .findByIdAndTenantId(userId, tenantid)
                .orElseThrow(() ->
                        new RuntimeException("Notification preferences not found"));

        NotificationPreferencesDTO dto = new NotificationPreferencesDTO();

        NotificationPreferencesDTO.Preferences preferences =
                new NotificationPreferencesDTO.Preferences();

        preferences.setOrderUpdatesEmail(
                user.isEmailNotified());

        preferences.setPromotionalOffers(
                user.isIspromotionalOffer());

        preferences.setSmsNotifications(
                user.isSMSNotified());

        dto.setPreferences(preferences);

        return dto;
    }

    @Transactional
    public NotificationPreferencesDTO updateprefences(
            CustomUserDetail userDetail,
            String tenantId,
            NotificationPreferencesRequestDto dto) {

        Long userId = userDetail.getId();

        User user = userRepos
                .findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        user.setEmailNotified(dto.isOrderUpdatesEmail());

        user.setIspromotionalOffer(dto.isPromotionalOffers());

        user.setSMSNotified(dto.isSmsNotifications());

        userRepos.save(user);

        return getPrefence(userDetail, tenantId);
    }

    public UserProfileUpdateResponse getUsserProfile(CustomUserDetail userDetail, String tenantId) {
        if (userDetail == null) {
            throw new UnauthorizedException("Please login First");
        }

        if (tenantId == null) {
            throw new TenantNoFoundException("Tenant Does Not exist");
        }

        User user = userRepos.findByTenantIdAndId(
                tenantId, userDetail.getUser().getId());

        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }
        return new UserProfileUpdateResponse(
                new UserProfileUpdateResponse.UserResponse(
                        user.getId(),
                        user.getFirstName(),
                        user.getLastName(),
                        user.getEmail(),
                        user.getMobileNumber(),
                        user.getDualAuthentication()
                )
        );
    }
}
