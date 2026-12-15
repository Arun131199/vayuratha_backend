package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Export shape for dashboard (company) users. Only these columns are written,
 * so password hashes and permission details never leave the server.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyUserExportRow {
    @ExportColumn(header = "User ID", order = 1)
    private Long id;

    @ExportColumn(header = "Name", order = 2)
    private String name;

    @ExportColumn(header = "Email", order = 3)
    private String email;

    @ExportColumn(header = "Role", order = 4)
    private String role;

    @ExportColumn(header = "Active", order = 5)
    private String active;

    @ExportColumn(header = "Two Factor", order = 6)
    private String twoFactorEnabled;

    @ExportColumn(header = "Archived", order = 7)
    private String archived;

    @ExportColumn(header = "Created On", order = 8)
    private LocalDateTime createdAt;
}
