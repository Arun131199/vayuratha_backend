package com.vayurathaEcom.vayuecom.enitity.events;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "app_config")
public class AppConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    @Builder.Default
    private Boolean eventTabEnabled = false;

    /** Older builds (Play Console version code) must update before they can be used. Empty: no limit. */
    private Integer minCustomerBuild;

    private Integer minPilotBuild;
}
