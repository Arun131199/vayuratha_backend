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
    /** available: both courses are open. separately: their prices added up. */
    public record Combo(boolean available, BigDecimal separately, List<ComboCourse> courses) {}

    /** owned: this customer already bought it. */
    public record ComboCourse(Long id, String courseName, String courseImage, BigDecimal price, String duration, boolean rpc, boolean owned) {}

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
    /** Booked with documents and an RPTO, not in the normal course checkout. */
    private boolean rpc;
    /** Null for a normal course. */
    private Combo combo;
    private String tag;
    private BigDecimal initialAmount;
    private String candidatesText;
    private String instructor;
    private Integer maxStudents;
    private Integer enrolledCount;
    private LocalDateTime createdAt;
    private boolean isWishlisted;
    private boolean isInCart;
    private boolean isEnrolled;
    private Integer userProgressPercent;
}
