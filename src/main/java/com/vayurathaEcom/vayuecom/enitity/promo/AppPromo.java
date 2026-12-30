package com.vayurathaEcom.vayuecom.enitity.promo;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

/**
 * An ad on the customer app's "Pilot is on the way" page. Called "promo" in code and addresses because ad blockers
 * in staff browsers block anything named "ads".
 */
@Entity
@Table(name = "app_promos", schema = "ecom")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppPromo {

    /** Where a tap goes. The app must know a new name before it is added here. */
    public enum Target { NONE, STORE, SERVICE, COURSES, REFER, LINK }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 80)
    private String title;
    /** The other company, shown with "Sponsored". Empty: our own offer. */
    @Column(length = 80)
    private String sponsor;
    @Column(nullable = false, length = 20)
    private String buttonText;
    @Column(nullable = false, length = 20)
    private String target;
    @Column(length = 500)
    private String linkUrl;
    /** Object name in the bucket */
    @Column(nullable = false, length = 200)
    private String mediaKey;
    @Column(nullable = false)
    private boolean video;
    /** Both days included, India time */
    @Column(nullable = false)
    private LocalDate startDate;
    @Column(nullable = false)
    private LocalDate endDate;
    @Column(nullable = false)
    private boolean active;
    @Column(nullable = false)
    private Instant createdAt;
}
