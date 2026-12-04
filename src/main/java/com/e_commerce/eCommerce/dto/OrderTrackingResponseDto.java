package com.e_commerce.eCommerce.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class OrderTrackingResponseDto {

    private String orderId;
    private String currentStatus;
    private String returnStatus;
    private String courierName;
    private String trackingNumber;
    private String estimatedDelivery;
    private List<OrderTrackingHistoryDto> history;
    private List<ReturnTrackingHistory> returnHistory;

}