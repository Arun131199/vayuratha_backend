package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enums.Permission;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CompanyLoginResponseDTO {
    private String token;
    private Long id;
    private String name;
    private String email;
    private String role;
    private Set<Permission> permissions;
}
