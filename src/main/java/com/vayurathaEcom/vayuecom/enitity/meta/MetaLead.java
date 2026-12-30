package com.vayurathaEcom.vayuecom.enitity.meta;

import com.vayurathaEcom.vayuecom.enums.meta.MetaLeadStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** One filled form from a Facebook or Instagram ad. Who works on it is in lead_assignments (type META). */
@Entity
@Table(name = "meta_leads", schema = "ecom", indexes = {@Index(columnList = "received_at"), @Index(columnList = "ad_id")})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetaLead {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Meta's own number, so a lead is never saved twice. */
    @Column(name = "leadgen_id", nullable = false, unique = true, length = 40)
    private String leadgenId;
    @Column(length = 40)
    private String formId;
    @Column(length = 300)
    private String formName;
    @Column(name = "ad_id", length = 40)
    private String adId;
    @Column(length = 300)
    private String adName;
    @Column(length = 300)
    private String campaignName;

    @Column(length = 200)
    private String fullName;
    @Column(length = 40)
    private String mobile;
    @Column(length = 200)
    private String email;
    @Column(length = 150)
    private String city;
    /** Every question and answer of the form, as JSON. */
    @Column(columnDefinition = "TEXT")
    private String answers;

    /** When the customer sent the form. */
    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;
    /** When it reached this dashboard. */
    @Column(nullable = false)
    private LocalDateTime importedAt;

    // text, not a database enum, so a new status needs no database change
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private MetaLeadStatus status;
    private LocalDateTime remindedAt;
}
