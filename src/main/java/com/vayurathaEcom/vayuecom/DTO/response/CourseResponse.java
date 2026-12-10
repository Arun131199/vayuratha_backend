package com.vayurathaEcom.vayuecom.DTO.response;

import com.vayurathaEcom.vayuecom.enitity.course.CourseSchedule;
import com.vayurathaEcom.vayuecom.enums.CourseStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CourseResponse {
    private Long id;
    private String courseId;
    private String courseName;
    private String courseCode;
    private String courseDescription;
    private String courseImage;
    private BigDecimal coursePrice;
    private String courseCategory;
    private Long categoryId;
    private String courseDuration;
    private List<CourseSchedule> courseSchedule;
    private CourseStatus courseStatus;
    private List<String> courseHighlights;
    private List<String> courseLearnContent;
    private List<String> courseMedia;
    private String instructor;
    private Integer maxStudents;
    private Integer enrolledCount;
    private LocalDateTime createdAt;
    private boolean isWishlisted;
    private boolean isInCart;
    private boolean isEnrolled;
    private Integer userProgressPercent;
}
