package com.vayurathaEcom.vayuecom.enitity.meta;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** The Facebook connection and the lead sharing settings. One row, id 1. */
@Entity
@Table(name = "meta_config", schema = "ecom")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetaConfig {
    @Id
    private Long id;

    @Column(length = 40)
    private String pageId;
    @Column(length = 200)
    private String pageName;
    @Column(length = 40)
    private String adAccountId;

    /** Encrypted, see MetaTokenCipher. Never sent to the dashboard. */
    @Column(columnDefinition = "TEXT")
    private String accessTokenCipher;

    private LocalDateTime lastCheckedAt;
    private Integer lastNewLeads;
    @Column(length = 500)
    private String lastError;

    @Builder.Default
    private Boolean shareOn = false;
    /** Office hours without contact before a reminder. 0 = no reminder. */
    @Builder.Default
    private Integer remindHours = 2;
}
