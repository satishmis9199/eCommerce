package com.e_commerce.eCommerce.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String tenantId;

    private Long vendorId;

    private Long userId;

    private Long orderAddressId;

    @Column(unique = true)
    private String orderNumber;

    @Enumerated(EnumType.STRING)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    private PaymentStatus paymentStatus;
    @Column(name = "payment_collected_at")
    private LocalDateTime paymentCollectedAt;

    @Column(name = "payment_collected_by")
    private Long paymentCollectedBy;
    @Column(name = "payment_collected_amount", precision = 12, scale = 2)
    private BigDecimal paymentCollectedAmount;
    @Enumerated(EnumType.STRING)
    private OrderStatus orderStatus;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReturnStatus returnStatus = ReturnStatus.NONE;
    @Column(precision = 12, scale = 2)
    private BigDecimal subtotal;
    @Column(name = "payment_mode")
    private String paymentMode;
    @Column(precision = 12, scale = 2)
    private BigDecimal discount;

    @Column(precision = 12, scale = 2)
    private BigDecimal shipping;

    @Column(precision = 12, scale = 2)
    private BigDecimal total;

    private Integer totalItems;

    private Integer totalQuantity;

    private String paymentReferenceId;

    private String remarks;

    private Integer rowState;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}