package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CourseCategoryResponse {
    private Long id;
    private String name;
    private String description;
    private String iconUrl;
    private Integer displayOrder;
    private Boolean active;
    private Long courseCount;
    private List<CourseResponse> courses;
    private LocalDateTime createdAt;
}
