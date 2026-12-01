package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "pending_reminder")
public class PendingReminder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    private Long itemId;

    private String itemType;  //products | courses | services

    private String status;  //pending | paid | cancelled

    private LocalDateTime createdAt;

    private LocalDateTime lastNotificationAt;

    private Integer notificationCount;
}
