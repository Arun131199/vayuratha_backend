package com.vayurathaEcom.vayuecom.enitity.course;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder

public class CourseSchedule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    @JsonIgnore
    private CoursesEntity course;

    @Column(nullable = false,name = "day_number")
    private Integer dayNumber;

    @Column(nullable = false,name = "day_label",length = 500)
    private String day;

    @Column(nullable = false,name = "topic",columnDefinition = "TEXT")
    private String topic;

    @ElementCollection
    @CollectionTable(name = "course_schedule_content", joinColumns = @JoinColumn(name = "schedule_id"))
    @Column(name = "content",columnDefinition = "TEXT")
    private List<String> content;


}
