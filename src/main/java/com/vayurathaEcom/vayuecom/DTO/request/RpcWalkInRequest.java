package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Student who visited directly and is added to a batch by the admin.
 * Only name, mobile, payment status and the batch (path variable) are required.
 */
@Data
public class RpcWalkInRequest {
    // Rupees collected now, when paid. Null: the full fee
    private java.math.BigDecimal amountPaid;


    @NotBlank(message = "Name is required")
    @Size(max = 100, message = "Name is too long")
    private String username;

    @NotBlank(message = "Mobile number is required")
    @Pattern(regexp = "^\\+?[0-9][0-9 \\-]{9,14}$", message = "Enter a valid mobile number")
    private String mobile;

    // SUCCESS = paid directly (cash / UPI / card), PENDING = not paid yet
    @NotNull(message = "Payment status is required")
    private PaymentStatus paymentStatus;

    // e.g. "Cash", "UPI ref 123456"
    @Size(max = 300, message = "Payment note is too long")
    private String paymentNote;

    @Email(message = "Enter a valid email")
    private String email;

    private String age;

    private String gender;

    private String address;

    private String city;

    private String state;

    private String postalCode;
}