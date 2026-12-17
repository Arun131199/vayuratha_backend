package com.vayurathaEcom.vayuecom.DTO.request;


import com.vayurathaEcom.vayuecom.enums.AddressType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserAddressRequest {
    @NotNull(message = "Address type required")
    private AddressType addressType;

    @NotBlank(message = "Full name required")
    private String fullName;

    @NotBlank(message = "Mobile required")
    @Pattern(regexp = "^[6-9]\\d{9}$",
            message = "Invalid mobile number")
    private String mobile;

    @NotBlank(message = "Address required")
    private String address;

    @NotBlank(message = "City required")
    private String city;

    @NotBlank(message = "State required")
    private String state;

    @NotBlank(message = "Postal code required")
    @Pattern(regexp = "^[1-9][0-9]{5}$",
            message = "Invalid postal code")
    private String postalCode;

    @Builder.Default
    private String country = "India";

    private String landmark;

    @DecimalMin(value = "-90", message = "Invalid map location")
    @DecimalMax(value = "90", message = "Invalid map location")
    private Double latitude;

    @DecimalMin(value = "-180", message = "Invalid map location")
    @DecimalMax(value = "180", message = "Invalid map location")
    private Double longitude;

    @Builder.Default
    private boolean isDefault = false;
}
