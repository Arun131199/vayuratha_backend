package com.vayurathaEcom.vayuecom.DTO.request;


import com.vayurathaEcom.vayuecom.enitity.course.CourseSchedule;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CourseRequestDTO {
    @NotBlank(message = "Course name is required")
    private String courseName;

    @NotBlank(message = "Course code is required")
    private String courseCode;

    @NotBlank(message = "Description is required")
    private String courseDescription;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.0",message = "Price must be positive")
    private BigDecimal coursePrice;

    @NotBlank(message = "Category is required")
    private String courseCategory;

    @NotBlank(message = "Duration is required")
    private String courseDuration;

    @NotEmpty(message = "Schedule required")
    private List<CourseSchedule> courseSchedule;

    @NotEmpty(message = "Highlights required")
    private List<String> courseHighlights;

    @NotEmpty(message = "Learn content required")
    private List<String> courseLearnContent;

    /** Two courses: this is a combo of them. Empty: a normal course. */
    private List<Long> comboCourseIds;

    /** Left out by an older dashboard: kept as it was. Empty: removed. */
    private String tag;
    /** 0: full payment only. */
    private BigDecimal initialAmount;
    private String candidatesText;
    private String instructor;
    private Integer maxStudents;
    private Long categoryId;
}
