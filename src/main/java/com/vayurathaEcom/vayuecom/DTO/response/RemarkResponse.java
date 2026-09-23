package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RemarkResponse {
    private Long id;
    private String remark;
    private Long employeeId;
    private String employeeName;
    private LocalDateTime createdAt;
}