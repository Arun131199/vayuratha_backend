package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.AuthProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserResponseDto {
    private Long id;
    private String name;
    private String email;
    private String mobile;
    private String profileImage;
    private AuthProvider authProvider;
    private Boolean mobileVerified;
    private Boolean emailVerified;
    private Boolean active;
    private String referralCode;
    private Long referredById;
    private Long referralCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
