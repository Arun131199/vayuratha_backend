package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.AddressType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserAddressResponse {
    private Long id;
    private Long userId;
    private String addressId;
    private AddressType addressType;
    private String fullName;
    private String mobile;
    private String address;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private String landmark;
    private Double latitude;
    private Double longitude;
    private boolean isDefault;
    private LocalDateTime createdAt;
}
