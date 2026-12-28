package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "notification_log", indexes = @Index(name = "idx_notification_log_user", columnList = "user_id, id"))
@Data
@AllArgsConstructor
@NoArgsConstructor

public class NotificationLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id",nullable = false)
    private Long userId;

    @Column(nullable = false, length = 40)
    private String segment;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 1000)
    private String body;

    /** Screen the app opens when it is tapped; null in rows saved before this column existed. */
    @Column(length = 50)
    private String target;

    @Column(name = "image_url", length = 1000)
    private String imageUrl;

    @Column(name = "sent_by", length = 150)
    private String sentBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
