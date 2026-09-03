package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.PaymentType;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PlaceOrderRequest {
    @NotNull(message = "User ID required")
    private Long userId;

    @NotBlank(message = "Customer name required")
    private String customerName;

    @NotBlank(message = "Email required")
    @Email(message = "Invalid email")
    private String customerEmail;

    @NotBlank(message = "Mobile required")
    @Pattern(regexp = "^[6-9]\\d{9}$", message = "Invalid mobile")
    private String customerMobile;

    @NotBlank(message = "Address required")
    private String address;

    @NotBlank(message = "City required")
    private String city;

    @NotBlank(message = "State required")
    private String state;

    @NotBlank(message = "Postal code required")
    private String postalCode;

    @NotEmpty(message = "Items required")
    private List<OrderItemRequest> items;

    @NotNull(message = "Payment type required")
    private PaymentType paymentType;

    private String paymentId;

    private String paymentReference;

    private String specialInstructions;

    private Long addressId;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class OrderItemRequest {
        @NotNull
        private Long productId;

        @NotNull
        @Min(value = 1,
                message = "Quantity min 1")
        private Integer quantity;
    }

}
