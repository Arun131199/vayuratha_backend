package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Export shape for mobile app users. Only these columns are written to the file,
 * so the User entity's password hash, OTPs and push token never leave the server.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MobileUserExportRow {
    @ExportColumn(header = "User ID", order = 1)
    private Long id;

    @ExportColumn(header = "Name", order = 2)
    private String name;

    @ExportColumn(header = "Email", order = 3)
    private String email;

    @ExportColumn(header = "Mobile", order = 4)
    private String mobile;

    @ExportColumn(header = "Referral Code", order = 5)
    private String referralCode;

    @ExportColumn(header = "Referred Users", order = 6)
    private Long referralCount;

    @ExportColumn(header = "Active", order = 7)
    private String active;

    @ExportColumn(header = "Registered On", order = 8)
    private LocalDateTime createdAt;
}
