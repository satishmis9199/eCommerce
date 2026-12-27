package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.constants.GlobalConstants;
import com.e_commerce.eCommerce.dto.OrderUpdatRequestDTO;
import com.e_commerce.eCommerce.entity.*;
import com.e_commerce.eCommerce.event.OrderDeliveredEvent;
import com.e_commerce.eCommerce.exception.OrderNotFoundException;
import com.e_commerce.eCommerce.exception.VendorRequestException;
import com.e_commerce.eCommerce.exception.vendorNotFoundException;
import com.e_commerce.eCommerce.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@Slf4j
@AllArgsConstructor
public class AdminOrderService {

    private VendorRepository vendorRepository;
    private OrderRepository orderRepository;
    private OrderTrackingrepository orderTrackingrepository;
    private final InvoiceRepository invoiceRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final CartsService cartsService;
    private final UserRepos userRepos;

    @Transactional
    public String updateStatus(CustomUserDetail userDetail, OrderUpdatRequestDTO orderUpdatRequestDTO, HttpServletRequest request) {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new VendorRequestException(HttpStatus.NOT_FOUND,"Invalid Tenant Id.");
        }
        if (userDetail == null || userDetail.getRole() != Roles.ADMIN) {
            throw new UsernameNotFoundException("Unauthorized Access.");
        }
        User user=userRepos.findByTenantIdAndId(tenantId, userDetail.getId());
        Vendor vendor = vendorRepository.findByTenantId(tenantId)
                .orElseThrow(() -> {
                    return new vendorNotFoundException("Vendor does not exist.");
                });
        Order order = orderRepository.findByTenantIdAndOrderNumber(
                tenantId,
                orderUpdatRequestDTO.getOrderId());
        if (order == null) {
            throw new OrderNotFoundException("Order does not exist.");
        }
        OrderStatus previousStatus = order.getOrderStatus();
        OrderStatus newStatus = OrderStatus.valueOf(orderUpdatRequestDTO.getStatus().toUpperCase());
        if (previousStatus == newStatus) {
            throw new OrderNotFoundException("Order is already in " + previousStatus + " status.");
        }
        if (newStatus.getSequence() <= previousStatus.getSequence()) {
            throw new OrderNotFoundException(
                    "Order cannot move back from "
                            + previousStatus + " to " + newStatus
            );
        }
        order.setUpdatedAt(LocalDateTime.now());
        order.setOrderStatus(newStatus);
        OrderTracking orderTracking = OrderTracking.builder()
                .tenantId(tenantId)
                .vendorId(vendor.getId())
                .orderId(order.getId())
                .previousStatus(previousStatus)
                .status(newStatus)
                .remarks(orderUpdatRequestDTO.getRemarks())
                .location(orderUpdatRequestDTO.getLocation())
                .changedBy(userDetail.getId())
                .changedByType(userDetail.getRole().name())
                .build();
       Order savedOrder= orderRepository.save(order);
       orderTrackingrepository.save(orderTracking);
       cartsService.sendOrdersNotification(user,savedOrder, GlobalConstants.orderUpdateTemaplate,GlobalConstants.ORDER_STATUS_EMAIL_SUBJECT,tenantId,request);
        if (newStatus == OrderStatus.DELIVERED) {
            eventPublisher.publishEvent(
                    new OrderDeliveredEvent(
                            order.getOrderNumber(),
                            userDetail.getUser(),
                            tenantId
                    )
            );
        }
        
        return "Order status updated successfully.";
    }
    public String getOrderInvoice(String orderId, String tenantid) {
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("OrderId Cannot be null");
        }

        Map<String, Object> invoiceDetails = invoiceRepository.findOrderInvoice(orderId, tenantid);
        if (invoiceDetails == null || invoiceDetails.isEmpty()) {
            throw new OrderNotFoundException("Please Generate a Invoice");
        }
        Object statusObj = invoiceDetails.get("Status");
        if (statusObj == null) {
            throw new IllegalStateException("Invoice status not found");
        }
        String invoiceStatus = statusObj.toString();

        if (invoiceStatus.equalsIgnoreCase(InvoiceStatus.FAILED.name())) {
            throw new RuntimeException("Please Generate a Invoice");
        }

        if (invoiceStatus.equalsIgnoreCase(InvoiceStatus.GENERATING.name())) {
            throw new RuntimeException("Please try again after someTime");
        }

        Object urlObj = invoiceDetails.get("url");
        if (urlObj == null || urlObj.toString().isBlank()) {
            throw new RuntimeException("Please Generate Again");
        }

        return urlObj.toString();
    }
    @Transactional
    public String generatePdfInvoice(String orderId, String tenantId) {
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("OrderId Cannot be null");
        }
        Map<String,Object> orderDetails=orderRepository.findOrderDetails(orderId,tenantId);
        if (orderDetails == null || orderDetails.isEmpty()) {
            throw new OrderNotFoundException("Order Not found");
        }
        Object orderNumber=orderDetails.get("OrderNumber");
        Object userId=orderDetails.get("UserId");
        Object TenantId=orderDetails.get("TenantId");
        Object orderStatus=orderDetails.get("status");
        if (orderNumber == null || orderNumber.toString().isBlank()) {
            throw new RuntimeException("order Number Null");
        }
        if (userId == null || userId.toString().isBlank()) {
            throw new RuntimeException("User Id  Null");
        }
        if (TenantId == null || TenantId.toString().isBlank()) {
            throw new RuntimeException("Tenant Id Null");
        }
        if (orderStatus == null || orderStatus.toString().isBlank()) {
            throw new RuntimeException("Status Is Null");
        }
        if(!orderStatus.toString().equalsIgnoreCase(String.valueOf(OrderStatus.DELIVERED))){
            throw new RuntimeException("Invoice cannot be Generated before Order Delivery");
        }
        Map<String, Object> invoiceDetails = invoiceRepository.findOrderInvoice(orderId, tenantId);
        User user=userRepos.findByTenantIdAndId(tenantId,Long.valueOf(userId.toString()));
        if (invoiceDetails == null ||
                invoiceDetails.isEmpty()) {

            eventPublisher.publishEvent(
                    new OrderDeliveredEvent(
                            orderNumber.toString(),
                            user,
                            tenantId
                    )
            );
            return "Invoice Generating has Been Started";
        }
        Object invoiceStatus=invoiceDetails.get("Status");


        Object invoiceGeneratedAt = invoiceDetails.get("invoiceGeneratedAt");
        Object invid=invoiceDetails.get("invoiceId");
        Long id=(Long) invid;

        if (invoiceGeneratedAt == null) {
            throw new OrderNotFoundException("Invoice generated time not found");
        }

        LocalDateTime generatedAt = (LocalDateTime) invoiceGeneratedAt;


        if(invoiceStatus.toString().equalsIgnoreCase(String.valueOf(InvoiceStatus.GENERATING)) && generatedAt.isBefore(LocalDateTime.now().minusMinutes(10))){
            Invoice invoice=invoiceRepository.findByIdAndTenantId(id,tenantId);
           invoice.setStatus(InvoiceStatus.FAILED);
           invoice.setUpdatedAt(LocalDateTime.now());
            eventPublisher.publishEvent(
                    new OrderDeliveredEvent(
                            orderNumber.toString(),
                            user,
                            tenantId
                    )
            );
            return "Invoice Regeneration Started SuccessFully";

        }else if(invoiceStatus.toString().equalsIgnoreCase(String.valueOf(InvoiceStatus.GENERATED))){
            throw new RuntimeException(
                    "Invoice is already generated"
            );

        }
        eventPublisher.publishEvent(
                new OrderDeliveredEvent(
                        orderNumber.toString(),
                        user,
                        tenantId
                )
        );
        return "Invoice Generating has Been Started";

    }
}
