package com.e_commerce.eCommerce.constants;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.enums.VendorRequestStatus;
import org.springframework.security.core.Authentication;

public final class GlobalConstants {

    private GlobalConstants() {
    }
    public static final String orderPlacedTemaplate="order-confirmstion";
    public static final String orderUpdateTemaplate="order-status-update";
    public static final String ORDER_STATUS_EMAIL_SUBJECT = "Order Status Update";
    public static final String  CloseShopUrI="/api/shop-closed";

    public static final Integer BatchSize=30;
    public static final String orderPlacedSubject="Your Order Has Been Successfully Placed – Order Confirmation";
    private static final String VENDOR_REQUEST_PENDING =
            "Your vendor request has been submitted successfully.";
    public static final String INACTIVE_LOGIN="email/inactive-user-reminder.html";
    public static final int MIN_GAP_BETWEEN_REMINDERS_DAYS = 5;


    private static final String VENDOR_REQUEST_CONTACTED =
            "Our team has contacted you and your request is being processed.";

    private static final String VENDOR_REQUEST_APPROVED =
            "Your vendor request has been approved. Our team will contact you with the next steps.";

    private static final String VENDOR_REQUEST_REJECTED =
            "Your vendor request was not approved.";

    public static String getVendorRequestStatusMessage(
            VendorRequestStatus status
    ) {
        return switch (status) {

            case PENDING ->
                    VENDOR_REQUEST_PENDING;

            case CONTACTED ->
                    VENDOR_REQUEST_CONTACTED;

            case APPROVED ->
                    VENDOR_REQUEST_APPROVED;

            case REJECTED ->
                    VENDOR_REQUEST_REJECTED;
        };
    }


    public static String resolveTenantId(String tenantId) {

        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalStateException(
                    "Tenant ID not found for authenticated vendor"
            );
        }

        return tenantId;
    }

}