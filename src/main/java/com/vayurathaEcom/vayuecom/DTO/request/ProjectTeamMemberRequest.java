package com.vayurathaEcom.vayuecom.DTO.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProjectTeamMemberRequest {
    private String initials;
    private String name;
    private String role;
}