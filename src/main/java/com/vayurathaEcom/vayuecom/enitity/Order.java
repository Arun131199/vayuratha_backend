package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import com.vayurathaEcom.vayuecom.enums.OrderStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Data
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "Id",order = 0, skip = true)
    private Long id;

    @Column(name = "order_id",unique = true, nullable = false)
    @ExportColumn(header = "Order ID", order = 1)
    private String orderId;

    @Column(name = "user_id", nullable = false)
    @ExportColumn(header = "User ID", order = 2)
    private Long userId;

    @Column(name = "customer_name", nullable = false)
    @ExportColumn(header = "Customer Name",order = 3)
    private String customerName;

    @Column(name = "customer_email")
    @ExportColumn(header = "Email", order = 4)
    private String customerEmail;

    @Column(name = "customer_mobile",nullable = false)
    @ExportColumn(header = "Mobile", order = 5)
    private String customerMobile;

    @Column(nullable = false)
    @ExportColumn(header = "Address", order = 6)
    private String address;

    @Column
    @ExportColumn(header = "City", order = 7)
    private String city;

    @Column
    @ExportColumn(header = "State", order = 8)
    private String state;

    @Column(name = "postal_code")
    @ExportColumn(header = "Postal Code", order = 9)
    private String postalCode;

    @OneToMany(mappedBy = "order",cascade = CascadeType.ALL,fetch = FetchType.LAZY)
    private List<OrderItem> items;

    @Column(name = "total_amount",nullable = false, precision = 10, scale = 2)
    @ExportColumn(header = "Total Amount",order = 10)
    private BigDecimal totalAmount;

    @Column(name = "payment_id")
    @ExportColumn(header = "Payment ID", order = 11)
    private String paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_type")
    @ExportColumn(header = "Payment Type",
            order = 12)
    private PaymentType paymentType;

    @Column(name = "payment_reference")
    @ExportColumn(header = "Payment Reference",
            order = 13)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status",nullable = false)
    @ExportColumn(header = "Payment Status",order = 14)
    @Builder.Default
    private PaymentStatus paymentStatus =PaymentStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", nullable = false)
    @ExportColumn(header = "Order Status",order = 15)
    @Builder.Default
    private OrderStatus orderStatus =
            OrderStatus.PENDING;

    /** Delivery charge included in totalAmount (0 when shipping was free). */
    @Column(name = "shipping_fee", precision = 10, scale = 2)
    private BigDecimal shippingFee;

    @Column(name = "special_instructions",
            columnDefinition = "TEXT")
    private String specialInstructions;

    // ---- Refund of a cancelled order (empty for orders cancelled before automatic refunds) ----
    /** What the customer really paid, taken from Razorpay. */
    @Column(name = "refund_amount", precision = 10, scale = 2)
    private BigDecimal refundAmount;

    /** NOT_APPLICABLE, PENDING, PROCESSED, FAILED */
    @Column(name = "refund_status", length = 20)
    private String refundStatus;

    @Column(name = "refund_id", length = 64)
    private String refundId;

    @Column(name = "refund_failure_reason", length = 500)
    private String refundFailureReason;

    @Column(name = "refund_attempts")
    private Integer refundAttempts;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    // ---- Courier shipment, added by staff on the dashboard and shown in the app's Track Order ----
    @Column(name = "courier_name", length = 100)
    private String courierName;

    @Column(name = "tracking_number", length = 100)
    private String trackingNumber;

    /** The courier's tracking page, if any. */
    @Column(name = "tracking_url", length = 500)
    private String trackingUrl;

    @Column(name = "shipment_updated_at")
    private LocalDateTime shipmentUpdatedAt;

    @CreationTimestamp
    @Column(name = "ordered_at", updatable = false)
    @ExportColumn(header = "Ordered At", order = 16)
    private LocalDateTime orderedAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
