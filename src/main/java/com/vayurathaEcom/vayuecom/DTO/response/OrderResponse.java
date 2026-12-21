package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.OrderStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OrderResponse {
    private Long id;
    private String orderId;
    private Long userId;
    private String customerName;
    private String customerEmail;
    private String customerMobile;
    private String address;
    private String city;
    private String state;
    private String postalCode;
    private List<OrderItemResponse> items;
    private BigDecimal totalAmount;
    private BigDecimal shippingFee;
    private String paymentId;
    private PaymentType paymentType;
    private String paymentReference;
    private PaymentStatus paymentStatus;
    private OrderStatus orderStatus;
    private String specialInstructions;
    private List<TrackingResponse> tracking;
    private LocalDateTime orderedAt;
    private BigDecimal refundAmount;
    private String refundStatus;
    private String refundId;
    private String refundFailureReason;
    private LocalDateTime refundedAt;
    private String courierName;
    private String trackingNumber;
    private String trackingUrl;
    private LocalDateTime shipmentUpdatedAt;
}
