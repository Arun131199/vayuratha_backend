package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LeadAssignmentResponse {
    private Long entityId;
    private Long employeeId;
    private String employeeName;
    private String employeeEmail;
    private LocalDateTime assignedAt;
}