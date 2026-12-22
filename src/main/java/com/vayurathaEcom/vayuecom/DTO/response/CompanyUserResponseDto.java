package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CompanyUserResponseDto {
    private Long id;
    private String name;
    private String email;
    private Long roleId;
    private String roleName;
    private Boolean active;
    private LocalDateTime createdAt;
    private List<ModulePermissionDto> permissions;
    private Boolean isOnline;
    private Boolean archived;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ModulePermissionDto {
        private String module;
        private boolean canCreate;
        private boolean canRead;
        private boolean canUpdate;
        private boolean canDelete;
        private boolean canImport;
        private boolean canExport;
        // modules with a single action: DASHBOARD_VIEW, LEADS_VIEW, NOTIFICATION_SEND
        private boolean canView;
        private boolean canSend;
    }
}