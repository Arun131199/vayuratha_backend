package com.vayurathaEcom.vayuecom.DTO.request;

import lombok.Data;
import java.util.List;

@Data
public class CourseReorderRequest {
    private List<Long> courseIds;
}