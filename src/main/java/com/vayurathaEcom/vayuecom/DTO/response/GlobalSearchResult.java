package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class GlobalSearchResult {
    private String type; // "PRODUCT", "SERVICE", "COURSE"
    private Long id;
    private String title;
    private String subtitle;
    private String image;
    private String price;
}