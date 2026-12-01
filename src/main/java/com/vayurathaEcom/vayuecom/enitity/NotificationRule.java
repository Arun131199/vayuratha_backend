package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "notification_rule", uniqueConstraints = @UniqueConstraint(columnNames = "segment"))
@Getter
@Setter
@NoArgsConstructor
public class NotificationRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String segment;

    @Column(nullable = false)
    private Boolean enabled = false;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 500)
    private String body;

    @Column(name = "delay_hours", nullable = false)
    private Integer delayHours;

    @Column(name = "repeat_hours", nullable = false)
    private Integer repeatHours;

    @Column(name = "max_reminders", nullable = false)
    private Integer maxReminders;

    @Column(name = "max_age_hours", nullable = false)
    private Integer maxAgeHours;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by", length = 150)
    private String updatedBy;
}