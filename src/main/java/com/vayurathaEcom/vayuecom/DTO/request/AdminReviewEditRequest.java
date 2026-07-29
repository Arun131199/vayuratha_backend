package com.vayurathaEcom.vayuecom.DTO.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AdminReviewEditRequest {
    private String review;
    private String adminReply;
    private Boolean isVisible;
    private Boolean isVerified;
}
