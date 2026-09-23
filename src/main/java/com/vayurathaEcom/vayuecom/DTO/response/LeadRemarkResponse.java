package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LeadRemarkResponse {
    private Long id;
    private String remark;
    private Long employeeId;
    private String employeeName;
    private LocalDateTime createdAt;
}