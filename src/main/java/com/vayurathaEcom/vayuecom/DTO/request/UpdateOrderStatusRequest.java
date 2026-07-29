package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.OrderStatus;
import com.vayurathaEcom.vayuecom.enums.TrackingStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Data

public class UpdateOrderStatusRequest {
    @NotNull(message = "Order status required")
    private OrderStatus orderStatus;

    private TrackingStatus trackingStatus;
    private String trackingDescription;
    private String trackingLocation;

}
