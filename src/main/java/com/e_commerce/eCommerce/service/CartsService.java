package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.CartLockManager;
import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.constants.GlobalConstants;
import com.e_commerce.eCommerce.controller.CartController;
import com.e_commerce.eCommerce.dto.*;
import com.e_commerce.eCommerce.dto.request.EmailRequestDto;
import com.e_commerce.eCommerce.dto.response.PincodeCheckResponse;
import com.e_commerce.eCommerce.entity.*;
import com.e_commerce.eCommerce.enums.NotificationType;
import com.e_commerce.eCommerce.event.OrderCreatedEvent;
import com.e_commerce.eCommerce.event.OrderTrackingEvent;
import com.e_commerce.eCommerce.exception.AddressNotFoundExecption;
import com.e_commerce.eCommerce.exception.OrderNotFoundException;
import com.e_commerce.eCommerce.exception.UnauthorizedException;
import com.e_commerce.eCommerce.exception.vendorNotFoundException;
import com.e_commerce.eCommerce.repository.*;
import com.e_commerce.eCommerce.util.Base64Util;
import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.ReentrantLock;

@Service
@AllArgsConstructor
@Slf4j
public class CartsService {
    private static final Logger logger = LoggerFactory.getLogger(CartController.class);
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final VendorRepository vendorRepository;
    private final AddressRepository addressRepository;
    private final OrderRepository orderRepository;
    private final OrderAddressRepository orderAddressRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductSalesAsyncService productSalesAsyncService;
    private final OrderTrackingrepository orderTrackingrepository;
    private final ApplicationEventPublisher eventPublisher;
    private final CartLockManager cartLockManager;
    private final CartTransactionalService cartTransactionalService;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private  final UserRepos userRepos;
    private final AuditLogService auditLogService;
    private final PincodeSevice pincodeSevice;
    private final VendorDeliveryPincodeRepository vendorDeliveryPincodeRepository;


    private final String keySecret = "yg04Jq5QC2yDIvBMWCslo1VC";

    private final String keyId = "rzp_test_TFRosJx8RugKLp";

    @Transactional
    public String addToCart(
            CustomUserDetail userDetail,
            AddToCartRequestDto dto) {

        User user = userDetail.getUser();

        String tenantId = TenantContext.getTenantId();

        Vendor vendor = vendorRepository
                .findByTenantId(tenantId)
                .orElseThrow(() ->
                        new RuntimeException("Vendor Does Not Exist"));

        ReentrantLock lock1 = cartLockManager.getLock(
                tenantId,
                vendor.getId(),
                user.getId()
        );

        lock1.lock();

        try {

            return cartTransactionalService.addToCartInternal(
                    user,
                    dto,
                    tenantId,
                    vendor
            );

        } finally {
            lock1.unlock();
        }
    }

    public CartResponseDTO loadCartItems(CustomUserDetail userDetail) {

        CartResponseDTO cartResponseDTO = new CartResponseDTO();
        List<CartItemResponseDTO> items = new ArrayList<>();

        String tenantId = TenantContext.getTenantId();

        if (userDetail == null) {
            throw new RuntimeException("Invalid User");
        }

        User user = userDetail.getUser();

        Optional<Vendor> optionalVendor = vendorRepository.findByTenantId(tenantId);

        if (optionalVendor.isEmpty()) {
            throw new RuntimeException("Invalid Vendor OR Vendor does not exist");
        }

        Vendor vendor = optionalVendor.get();

        Cart cart = cartRepository.findByVendorIdAndUserIdAndTenantId(vendor.getId(), user.getId(),tenantId);

        if (cart == null) {
            cartResponseDTO.setItems(new ArrayList<>());
            cartResponseDTO.setCartCount(0);
            cartResponseDTO.setPricing(new CartPricingDTO());
            return cartResponseDTO;
        }

        List<CartItem> cartItems =
                cartItemRepository.findByCartIdAndUserId(cart.getId(), user.getId());

        BigDecimal subTotal = BigDecimal.ZERO;
        BigDecimal mrpTotal = BigDecimal.ZERO;

        int cartCount = 0;

        for (CartItem cartItem : cartItems) {

            Product product = productRepository.findByIdAndTenantIdAndVendorId(
                    cartItem.getProductId(),
                    tenantId,
                    vendor.getId()
            );

            CartItemResponseDTO item = CartItemResponseDTO.builder()
                    .itemId(cartItem.getId())
                    .productId(product.getId())
                    .name(product.getProductName())
                    .image(product.getProductImage())
                    .businessName(vendor.getBussinessName())
                    .brand(vendor.getStoreName())
                    .unitPrice(cartItem.getPrice())
                    .qty(cartItem.getQuantity())
                    .lineTotal(findLineTotal(cartItem.getPrice(), cartItem.getQuantity()))
                    .build();

            items.add(item);

            // Selling Price Total
            subTotal = subTotal.add(
                    cartItem.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()))
            );

            // MRP Total
            mrpTotal = mrpTotal.add(
                    product.getMrp().multiply(BigDecimal.valueOf(cartItem.getQuantity()))
            );

            // Unique products count
            cartCount++;
        }

        CartPricingDTO pricing = CartPricingDTO.builder()
                .subtotal(mrpTotal)
                .discount(subTotal.subtract(mrpTotal))
                .discountLabel(findDiscount(subTotal, mrpTotal) + " %OFF")
                .shipping(BigDecimal.ZERO)
                .shippingLabel("Free")
                .total(subTotal)
                .build();

        cartResponseDTO.setItems(items);
        cartResponseDTO.setPricing(pricing);
        cartResponseDTO.setCartCount(cartCount);

        return cartResponseDTO;
    }

    public BigDecimal findDiscount(BigDecimal subTotal, BigDecimal mrpTotal) {

        if (mrpTotal.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }

        return mrpTotal
                .subtract(subTotal)
                .multiply(BigDecimal.valueOf(100))
                .divide(mrpTotal, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal findLineTotal(BigDecimal sellingPrice, Integer quantity) {
        return sellingPrice.multiply(BigDecimal.valueOf(quantity));
    }


    public BigDecimal findTotalTotalPrice(int quantity, BigDecimal sellingPrice) {
        return sellingPrice.multiply(BigDecimal.valueOf(quantity));
    }

    @Transactional
    public AddressResponseDTO saveAdress(CustomUserDetail userDetail,
                                         AddressRequestDTO dto) {
        if (userDetail == null) {
            throw new RuntimeException("Please login first.");
        }

        User user = userDetail.getUser();

        String tenantId = TenantContext.getTenantId();

        if (tenantId == null || tenantId.isBlank()) {
            throw new RuntimeException("Invalid tenant.");
        }
        long count = addressRepository.countByUserIdAndTenantIdAndRowState(
                user.getId(), tenantId, 1);
        if (count >= 10) {
            throw new RuntimeException("Maximum 10 addresses are allowed.");
        }
        if (Boolean.TRUE.equals(dto.getIsDefault())) {

            List<Address> defaultAddresses =
                    addressRepository.findByUserIdAndTenantIdAndIsDefaultAndRowState(
                            user.getId(),
                            tenantId,
                            true,
                            1
                    );

            for (Address address : defaultAddresses) {
                address.setIsDefault(false);
            }

            addressRepository.saveAll(defaultAddresses);
        }

        Address address = new Address();

        address.setUserId(user.getId());
        address.setTenantId(tenantId);

        address.setLabel(dto.getLabel().trim());
        address.setFullName(dto.getFullName().trim());
        address.setMobileNumber(dto.getMobileNumber().trim());
        address.setAlternateMobile(dto.getAlternateMobile());
        address.setAddressLine1(dto.getAddressLine1().trim());
        address.setAddressLine2(dto.getAddressLine2());
        address.setLandmark(dto.getLandmark());
        address.setCity(dto.getCity().trim());
        address.setState(dto.getState().trim());
        address.setPostalCode(dto.getPostalCode().trim());
        address.setCountry(dto.getCountry().trim());
        address.setAddressType(dto.getAddressType());
        address.setIsDefault(Boolean.TRUE.equals(dto.getIsDefault()));
        address.setRowState(1);
        address.setCreatedAt(LocalDateTime.now());
        address.setUpdatedAt(LocalDateTime.now());
        Address savedAddress = addressRepository.save(address);
        return AddressResponseDTO.builder()
                .id(savedAddress.getId())
                .userId(savedAddress.getUserId())
                .tenantId(savedAddress.getTenantId())
                .label(savedAddress.getLabel())
                .fullName(savedAddress.getFullName())
                .mobileNumber(savedAddress.getMobileNumber())
                .alternateMobile(savedAddress.getAlternateMobile())
                .addressLine1(savedAddress.getAddressLine1())
                .addressLine2(savedAddress.getAddressLine2())
                .landmark(savedAddress.getLandmark())
                .city(savedAddress.getCity())
                .state(savedAddress.getState())
                .postalCode(savedAddress.getPostalCode())
                .country(savedAddress.getCountry())
                .addressType(savedAddress.getAddressType())
                .isDefault(savedAddress.getIsDefault())
                .rowState(savedAddress.getRowState())
                .createdAt(savedAddress.getCreatedAt())
                .updatedAt(savedAddress.getUpdatedAt())
                .build();
    }

    public List<AddressResponseDTO> getAllAddress(CustomUserDetail userDetail) {

        if (userDetail == null) {
            throw new UnauthorizedException("Please login first.");
        }

        User user = userDetail.getUser();
        String tenantId = TenantContext.getTenantId();

        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Invalid tenant.");
        }

        Vendor v = pincodeSevice.findVendorByTenantid(tenantId);
        List<Address> addresses = addressRepository
                .findByUserIdAndTenantIdAndRowState(
                        user.getId(),
                        tenantId,
                        1
                );

        boolean isPinCodeReq = v.isPincodeDeliverable();
        Set<String> deliverablePincodes = isPinCodeReq
                ? pincodeSevice.getAllDeliverablePincode(tenantId)
                : Collections.emptySet();
        return addresses.stream()
                .map(address -> {

                    boolean isDeliverable = !isPinCodeReq
                            || deliverablePincodes.contains(address.getPostalCode());

                    return AddressResponseDTO.builder()
                            .id(address.getId())
                            .userId(address.getUserId())
                            .tenantId(address.getTenantId())
                            .label(address.getLabel())
                            .fullName(address.getFullName())
                            .mobileNumber(address.getMobileNumber())
                            .alternateMobile(address.getAlternateMobile())
                            .addressLine1(address.getAddressLine1())
                            .addressLine2(address.getAddressLine2())
                            .landmark(address.getLandmark())
                            .city(address.getCity())
                            .state(address.getState())
                            .postalCode(address.getPostalCode())
                            .country(address.getCountry())
                            .addressType(address.getAddressType())
                            .isDefault(address.getIsDefault())
                            .isDeliverable(isDeliverable)
                            .rowState(address.getRowState())
                            .createdAt(address.getCreatedAt())
                            .updatedAt(address.getUpdatedAt())
                            .build();
                })
                .toList();
    }



    @Transactional
    public CheckoutResponseDTO placeOrder(CustomUserDetail userDetail,
                                          CheckoutRequestDTO dto,HttpServletRequest request) {
        List<OrderItem> orderItems = new ArrayList<>();
        if (userDetail == null) {
            throw new RuntimeException("Please login first.");
        }
        User user = userDetail.getUser();
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw new RuntimeException("Invalid Tenant");
        }
        Vendor vendor = pincodeSevice.findVendorByTenantid(tenantId);
        Address address=findUserAddress(dto.getAddressId(),
                user.getId(),
                tenantId);

        boolean isSpecPin = vendor.isPincodeDeliverable();
        if (isSpecPin) {
            Set<String> pincodes = pincodeSevice.getAllDeliverablePincode(tenantId);
            if (address.getPostalCode() == null || !pincodes.contains(address.getPostalCode().trim())) {
                throw new RuntimeException("Delivery is not available for this pincode.");
            }
        }

        Cart cart = cartRepository
                .findByTenantIdAndVendorIdAndUserIdAndRowState(
                        tenantId,
                        vendor.getId(),
                        user.getId(),
                        1
                );

        if (cart == null) {
            throw new RuntimeException("Cart is empty");
        }
        List<CartItem> cartItems = cartItemRepository.findByCartId(cart.getId());

        if (cartItems.isEmpty()) {
            throw new RuntimeException("Cart is empty");
        }
        int canceled = cancelPendingOrder(user, tenantId);
        Order order = new Order();

        order.setTenantId(tenantId);
        order.setVendorId(vendor.getId());
        order.setUserId(user.getId());
        order.setPaymentMethod(dto.getPaymentMethod());

        if (dto.getPaymentMethod() == PaymentMethod.COD) {

            order.setPaymentStatus(PaymentStatus.PENDING);
            order.setOrderStatus(OrderStatus.PLACED);

        } else {

            order.setPaymentStatus(PaymentStatus.PENDING);
            order.setOrderStatus(OrderStatus.PAYMENT_PENDING);
        }

        order = orderRepository.save(order);
        OrderAddress savedAddress=saveOrderAddress(order,user,address,tenantId);
        order.setOrderAddressId(savedAddress.getId());
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartItem cartItem : cartItems) {
            Product product =
                    productRepository.findByIdAndTenantIdAndVendorId(
                            cartItem.getProductId(),
                            tenantId,
                            vendor.getId()
                    );

            if (product == null) {
                throw new RuntimeException("Product not found");
            }

            if (product.getStockQuantity() < cartItem.getQuantity()) {
                throw new RuntimeException(
                        product.getProductName() + " is out of stock"
                );
            }

            BigDecimal lineTotal =
                    product.getSellingPrice()
                            .multiply(
                                    BigDecimal.valueOf(cartItem.getQuantity())
                            );

            subtotal = subtotal.add(lineTotal);

            OrderItem item = new OrderItem();

            item.setOrderId(order.getId());
            item.setTenantId(tenantId);

            item.setProductId(product.getId());

            item.setProductName(product.getProductName());

            item.setQuantity(cartItem.getQuantity());

            item.setMrp(product.getMrp());

            item.setSellingPrice(product.getSellingPrice());

            item.setUnitPrice(product.getSellingPrice());

            item.setImageUrl(product.getProductImage());

            item.setLineTotal(lineTotal);
            orderItems.add(item);

            orderItemRepository.save(item);
        }
        productSalesAsyncService.updateSoldCount(orderItems, tenantId);
        String businessName = Optional.ofNullable(vendor.getBussinessName())
                .orElse("SHOP")
                .replaceAll("[^A-Za-z]", "")
                .toUpperCase();

        String prefix = businessName.isBlank()
                ? "SHOP"
                : businessName.substring(0, Math.min(4, businessName.length()));

        order.setOrderNumber(
                "ORD-" + prefix + "-" + order.getId()
        );
        order.setSubtotal(subtotal);

        order.setDiscount(BigDecimal.ZERO);

        order.setShipping(BigDecimal.ZERO);

        order.setTotal(subtotal);
        order.setReturnStatus(ReturnStatus.NONE);

        order.setTotalItems(cartItems.size());

        order.setTotalQuantity(
                cartItems.stream()
                        .mapToInt(CartItem::getQuantity)
                        .sum()
        );

        Order savedOrder =
                orderRepository.save(order);


        if (dto.getPaymentMethod() == PaymentMethod.ONLINE) {
            com.razorpay.Order razorpayOrder=null;
            Long userId=0L;
            try {

                RazorpayClient razorpayClient =
                        new RazorpayClient(keyId, keySecret);

                JSONObject orderRequest = new JSONObject();

                orderRequest.put(
                        "amount", savedOrder.getTotal()
                                .multiply(BigDecimal.valueOf(100))
                                .longValue()
                );

                orderRequest.put("currency", "INR");

                orderRequest.put("receipt", savedOrder.getOrderNumber());

                 razorpayOrder =
                        razorpayClient.orders.create(orderRequest);
                 userId=user.getId();


                savedOrder.setPaymentReferenceId(
                        razorpayOrder.get("id").toString()
                );

                orderRepository.save(savedOrder);


                return CheckoutResponseDTO.builder()
                        .orderId(savedOrder.getId())
                        .orderNumber(savedOrder.getOrderNumber())
                        .paymentMethod(savedOrder.getPaymentMethod())
                        .paymentStatus(savedOrder.getPaymentStatus())
                        .orderStatus(savedOrder.getOrderStatus())
                        .razorpay(
                                RazorpayResponseDTO.builder()
                                        .key(keyId)
                                        .orderId(razorpayOrder.get("id").toString())
                                        .amount(Long.parseLong(razorpayOrder.get("amount").toString()))
                                        .currency(razorpayOrder.get("currency").toString())
                                        .internalOrderId(savedOrder.getId())
                                        .orderNumber(savedOrder.getOrderNumber())
                                        .build()
                        )
                        .build();

            } catch (Exception e) {
                throw new RuntimeException("Unable to create Razorpay Order", e);
            }finally {
                if (razorpayOrder != null) {
                    auditLogService.saveAudit(
                            userId,
                            "Payment Online",
                            razorpayOrder.toString(),
                            0L
                    );
                }
            }
        }
        for (CartItem cartItem : cartItems) {
            Product product = productRepository.findByIdAndTenantIdAndVendorId(
                    cartItem.getProductId(),
                    tenantId,
                    vendor.getId()
            );
            if (product == null) {
                throw new RuntimeException("Product not found");
            }
            if (product.getStockQuantity() < cartItem.getQuantity()) {
                throw new RuntimeException(
                        product.getProductName() + " is out of stock"
                );
            }
            product.setStockQuantity(
                    product.getStockQuantity() - cartItem.getQuantity()
            );
            productRepository.save(product);
        }
        cartItemRepository.deleteAll(cartItems);
        cartRepository.delete(cart);
        eventPublisher.publishEvent(
                new OrderTrackingEvent(order.getId(), tenantId, vendor.getId())
        );
        OrderCreatedEvent orderCreatedEvent=new OrderCreatedEvent(
                savedOrder.getId(),
                tenantId,
                vendor.getId(),
                savedOrder.getTotal()

        );
        eventPublisher.publishEvent(orderCreatedEvent);
        notificationService.saveNotification(
                tenantId,
                vendor.getId(),
                savedOrder.getId(),
                NotificationType.NEW_ORDER,
                "New Order Received",
                "Order #" + savedOrder.getId() + " has been received."
        );

        Notifyvendor(request,vendor,user,savedOrder,tenantId);
        NotifyUser(request,vendor,user,savedOrder,tenantId);


        return CheckoutResponseDTO.builder()
                .orderId(savedOrder.getId())
                .orderNumber(savedOrder.getOrderNumber())
                .paymentMethod(savedOrder.getPaymentMethod())
                .paymentStatus(savedOrder.getPaymentStatus())
                .orderStatus(savedOrder.getOrderStatus())
                .build();
    }



    private OrderAddress saveOrderAddress(Order order, User user, Address address, String tenantId) {
        if(order ==null ){
            throw new OrderNotFoundException("Order Not Found");
        }
        if(user==null){
            throw new UsernameNotFoundException("Empty User");
        }
        if(address==null){
            throw new AddressNotFoundExecption("Empty Address");
        }
        OrderAddress orderAddress = OrderAddress.builder()
                .orderId(order.getId())
                .userId(user.getId())
                .tenantId(tenantId)
                .fullName(address.getFullName())
                .mobileNumber(user.getMobileNumber())
                .alternateMobile(address.getAlternateMobile())
                .addressLine1(address.getAddressLine1())
                .addressLine2(address.getAddressLine2())
                .landmark(address.getLandmark())
                .city(address.getCity())
                .state(address.getState())
                .country(address.getCountry())
                .addressType(address.getAddressType())
                .build();
        OrderAddress savedAddress =
                orderAddressRepository.save(orderAddress);
        return  savedAddress;
    }

    private int cancelPendingOrder(User user, String tenantId) {
        List<Order> order = orderRepository.findByTenantIdAndUserIdAndOrderStatus(tenantId, user.getId(), OrderStatus.PAYMENT_PENDING);
        List<Order> orderList = new ArrayList<>();
        int count = 0;
        if (order.size() > 0) {
            for (Order orders : order) {
                orders.setOrderStatus(OrderStatus.CANCELLED);
                orders.setPaymentStatus(PaymentStatus.FAILED);
                orders.setUpdatedAt(LocalDateTime.now());
                orderList.add(orders);
                count++;

            }
        }
        orderRepository.saveAll(orderList);
        return count;
    }


    @Transactional
    public void verifyOrderPayment(VerifyPaymentRequestDto dto, HttpServletRequest request) {
        String status = "";
        Payment payment=null;
        boolean isValid=false;
        String tenantId = TenantContext.getTenantId();
        Order order = orderRepository.findByTenantIdAndOrderNumber(
                tenantId,
                dto.getOrderId()
        );
        if (order == null) {
            throw new RuntimeException("Order not found");
        }
       Optional<User> user1=userRepos.findByIdAndTenantId(order.getUserId(),tenantId);
        if(user1.isEmpty() ){
            throw new UsernameNotFoundException("user Does not Found for Ordered Items");
        }
        User user=user1.get();
        Long userid=user.getId();
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            return;
        }
        isValid=validpaymentSignature(dto.getRazorpayPaymentId(),dto.getRazorpayOrderId(),dto.getRazorpaySignature());
        if(!isValid){
            throw new RuntimeException("Payment Signature is Not valid");
        }
        payment=fetchPaymentDetails(dto.getRazorpayPaymentId(),userid);

        if(payment==null){
            throw new RuntimeException("payment details is Null");
        }
        status=payment.get("status");
        logger.info("Status While Payment {}",status);
        if (status.equalsIgnoreCase("captured")) {
            if(payment.get("method")!=null){
                order.setPaymentMode(payment.get("method"));
            }else{
                order.setPaymentMode("Not Availble");
            }
            order.setPaymentReferenceId(dto.getRazorpayPaymentId());
            order.setPaymentStatus(PaymentStatus.PAID);
            order.setOrderStatus(OrderStatus.PLACED);

        } else if (status.equalsIgnoreCase("refunded")) {

            order.setPaymentStatus(PaymentStatus.REFUNDED);

            order.setOrderStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
            return;
        } else if (status.equalsIgnoreCase("failed")) {
            order.setPaymentReferenceId(dto.getRazorpayPaymentId());
            order.setPaymentStatus(PaymentStatus.FAILED);
            order.setOrderStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
            return;
        } else {
            throw new RuntimeException("Payment not completed.");
        }
        Order savedOrder= orderRepository.save(order);
        boolean reduction=reduceQuantity(savedOrder,tenantId);
//        if(user.isEmailNotified()){
            sendOrdersNotification(user,savedOrder, GlobalConstants.orderPlacedTemaplate,GlobalConstants.orderPlacedSubject,tenantId,request);
//        }
    }

    public void sendOrdersNotification(User user, Order savedOrder,String templateName,String subject,String tenantId,HttpServletRequest request) {
        log.info("Order Status Send Notification");
        String link="http://"+request.getServerName()+"/api/u1/v1/order-status?action="+ Base64Util.encode(savedOrder.getOrderNumber());
        EmailRequestDto emailRequest = EmailRequestDto.builder()
                .to(user.getEmail())
                .subject(subject)
                .templateName(templateName)
                .templateVariables(Map.of(
                        "tenantName", user.getFirstName(),
                        "customerName", user.getFirstName(),
                        "orderId", savedOrder.getOrderNumber(),
                        "orderDate",savedOrder.getCreatedAt(),
                        "paymentMethod", savedOrder.getPaymentMethod(),
                        "paymentStatus", savedOrder.getPaymentStatus(),
                        "email",user.getEmail(),
                        "orderTrackingUrl",link
                ))
                .build();
        emailService.sendEmailAsync(emailRequest,tenantId);
    }

    private Payment fetchPaymentDetails(String razorpayPaymentId,Long userid) {
        Payment payment=null;
        try {
            RazorpayClient razorpayClient = new RazorpayClient(keyId, keySecret);
            payment = razorpayClient.payments.fetch(razorpayPaymentId);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }finally {
            if (payment != null) {
                auditLogService.saveAudit(
                        userid,
                        "Verify payment",
                        payment.toString(),
                        0L
                );
            }
        }
        return payment;
    }

    private boolean validpaymentSignature(String razorpayPaymentId, String razzorPayOrderId, String PaymentSignature) {
        boolean isValid=false;
        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id",razzorPayOrderId);
            attributes.put("razorpay_payment_id",razorpayPaymentId );
            attributes.put("razorpay_signature",PaymentSignature );
            isValid=Utils.verifyPaymentSignature(attributes,keySecret);

        } catch (RazorpayException e) {
            isValid=false;
            logger.error("Error in Validating a Payment SIgnature {}",e.getMessage());

        }
        return isValid;
    }

    private boolean reduceQuantity(Order order,String tenantId) {
        List<OrderItem> orderItems =
                orderItemRepository.findByOrderId(order.getId());

        for (OrderItem item : orderItems) {
            Product product =
                    productRepository.findByIdAndTenantIdAndVendorId(
                            item.getProductId(),
                            tenantId,
                            order.getVendorId()
                    );
            if (product == null) {
                throw new RuntimeException("Product not found");
            }
            if (product.getStockQuantity() < item.getQuantity()) {
                throw new RuntimeException(
                        product.getProductName() + " is out of stock"
                );
            }
            product.setStockQuantity(
                    product.getStockQuantity() - item.getQuantity()
            );

            productRepository.save(product);
        }

        Cart cart = cartRepository.findByTenantIdAndVendorIdAndUserIdAndRowState(
                tenantId,
                order.getVendorId(),
                order.getUserId(),
                1
        );

        if (cart != null) {

            List<CartItem> cartItems =
                    cartItemRepository.findByCartId(cart.getId());

            cartItemRepository.deleteAll(cartItems);

            cartRepository.delete(cart);
        }
        return true;
    }

    @Transactional
    public String removeCartItems(Long itemId, CustomUserDetail userDetail) {

        if (userDetail == null) {
            throw new RuntimeException("Please login first");
        }

        String tenantId = TenantContext.getTenantId();

        if (tenantId == null || tenantId.isBlank()) {
            throw new RuntimeException("Invalid Tenant");
        }

        Long userId = userDetail.getUser().getId();

        logger.info("Removing cart item: {}, user: {}, tenant: {}",
                itemId, userId, tenantId);

        int deleted = cartItemRepository
                .deleteByIdAndUserId(itemId, userId);

        if (deleted > 0) {
            return "Item deleted successfully";
        }

        return "Item not available";
    }
    public void raceTest(
            Long userId,
            int threadCount
    ) throws InterruptedException {

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        CountDownLatch readyLatch =
                new CountDownLatch(threadCount);

        CountDownLatch startLatch =
                new CountDownLatch(1);

        CountDownLatch doneLatch =
                new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {

            final int threadNumber = i + 1;

            executor.submit(() -> {

                try {

                    System.out.println(
                            "Thread-" + threadNumber + " READY"
                    );

                    // Sabhi threads ready hone tak wait
                    readyLatch.countDown();

                    // 🔥 Yahan sab wait karenge
                    startLatch.await();

                    System.out.println(
                            "Thread-" + threadNumber
                                    + " -> addToCart START"
                    );

                    // Yahan tumhara actual test operation
                    testCartCreation(userId);

                    System.out.println(
                            "Thread-" + threadNumber
                                    + " -> addToCart END"
                    );

                } catch (Exception e) {

                    System.err.println(
                            "Thread-" + threadNumber
                                    + " FAILED: "
                                    + e.getMessage()
                    );

                } finally {

                    doneLatch.countDown();
                }
            });
        }
        readyLatch.await();


        startLatch.countDown();

        // Sabhi threads complete hone ka wait
        doneLatch.await();

        executor.shutdown();

    }

    private void testCartCreation(Long userId) {

        String tenantId =
                "4507c2a8-1f49-4622-bb7b-6bd9f0c0ce93";

        Long vendorId = 1L;

        ReentrantLock lock =
                cartLockManager.getLock(
                        tenantId,
                        vendorId,
                        userId
                );

        lock.lock();

        try {

            System.out.println(
                    Thread.currentThread().getName()
                            + " ACQUIRED LOCK"
            );

            Optional<Cart> existingCart =
                    cartRepository
                            .findByTenantIdAndVendorIdAndUserId(
                                    tenantId,
                                    vendorId,
                                     userId
                            );

            if (existingCart.isPresent()) {

                System.out.println(
                        Thread.currentThread().getName()
                                + " -> CART ALREADY EXISTS: "
                                + existingCart.get().getId()
                );

                return;
            }

            // Race window ko visible banane ke liye
            Thread.sleep(1000);

            Cart cart = new Cart();

            cart.setTenantId(tenantId);
            cart.setVendorId(vendorId);
            cart.setUserId(userId);
            cart.setRowState(1);

            cartRepository.save(cart);

            System.out.println(
                    Thread.currentThread().getName()
                            + " -> CART CREATED: "
                            + cart.getId()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

        } finally {

            lock.unlock();

            System.out.println(
                    Thread.currentThread().getName()
                            + " RELEASED LOCK"
            );
        }
    }
    private Address findUserAddress(Long id,Long userid,String tenantId){
        Optional<Address> address = addressRepository
                .findByIdAndUserIdAndTenantIdAndRowState(
                       id,
                        userid,
                        tenantId,
                        1
                );
        if(address.isEmpty() || address==null){
            throw new AddressNotFoundExecption("Address Not Exist for This user");
        }
        return address.get();
    }

    public PincodeCheckResponse checkAvailability(String pincode, String tenantId) {

        boolean checkEnabled = pincodeSevice.isVenodorSpecificDelivery(tenantId);
        final String pin = pincode.trim();

        if (!checkEnabled) {
            return new PincodeCheckResponse(pin, true, null, null, null, "Delivery available");
        }

        return vendorDeliveryPincodeRepository
                .findByTenantIdAndPincodeAndIsActiveTrue(tenantId, pin)
                .map(p -> new PincodeCheckResponse(
                        pin, true, p.getCity(), p.getState(),
                        p.getEstimatedDays(), "Delivery available"))
                .orElseGet(() -> new PincodeCheckResponse(
                        pin, false, null, null, null,
                        "Sorry, we don't deliver to this pincode yet."));
    }
        private Set<String> getDeliveryPincodes() {
            Set<String> supportedPincode=new HashSet<>();
            supportedPincode.add("847203");
            return supportedPincode;
        }
        public void Notifyvendor(HttpServletRequest request,Vendor vendor,User user,Order savedOrder,String TenantId){
            String vendorLink = "https://" + request.getServerName()
                    + "/api/vendor/v1/login";
            EmailRequestDto vendorEmailRequest = EmailRequestDto.builder()
                    .to(vendor.getEmail())
                    .subject("New Order Received – " + savedOrder.getOrderNumber())
                    .templateName("new-order-received")
                    .templateVariables(Map.of(
                            "tenantName", vendor.getFirstName(),
                            "customerName", user.getFirstName(),
                            "orderId", savedOrder.getOrderNumber(),
                            "orderDate", savedOrder.getCreatedAt(),
                            "paymentMethod", savedOrder.getPaymentMethod(),
                            "paymentStatus", savedOrder.getPaymentStatus(),
                            "customerEmail", user.getEmail(),
                            "orderTrackingUrl", vendorLink
                    ))
                    .build();

            emailService.sendEmailAsync(vendorEmailRequest, TenantId);
        }
    private void NotifyUser(HttpServletRequest request, Vendor vendor, User user, Order savedOrder, String tenantId) {
        if(user.isEmailNotified()){
            String link="http://"+request.getServerName()+"/api/u1/v1/order-status?action="+ Base64Util.encode(savedOrder.getOrderNumber());
            EmailRequestDto emailRequest = EmailRequestDto.builder()
                    .to(user.getEmail())
                    .subject("Your Order Has Been Successfully Placed – Order Confirmation")
                    .templateName("order-confirmstion")
                    .templateVariables(Map.of(
                            "tenantName", vendor.getFirstName(),
                            "customerName", user.getFirstName(),
                            "orderId", savedOrder.getOrderNumber(),
                            "orderDate",savedOrder.getCreatedAt(),
                            "paymentMethod", savedOrder.getPaymentMethod(),
                            "paymentStatus", savedOrder.getPaymentStatus(),
                            "email",vendor.getEmail(),
                            "orderTrackingUrl",link
                    ))
                    .build();
            emailService.sendEmailAsync(emailRequest,tenantId);
        }
    }
}
