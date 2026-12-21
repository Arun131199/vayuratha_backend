package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.enums.BatchDay;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "rpc_batch_slots",
        schema = "ecom",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_rpc_batch_slot_rpto_date", columnNames = {"rpto_id", "batch_date"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcBatchSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Training centre of this batch. Null only until RptoMigration has run. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "rpto_id")
    private Rpto rpto;

    @Column(name = "batch_date", nullable = false)
    private LocalDate batchDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "batch_day", nullable = false)
    private BatchDay batchDay;

    @Column(name = "max_students", nullable = false)
    @Builder.Default
    private Integer maxStudents = 5;

    @Column(name = "booked_students", nullable = false)
    @Builder.Default
    private Integer bookedStudents = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private SlotStatus status = SlotStatus.AVAILABLE;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        LocalDateTime now = LocalDateTime.now();

        if (createdAt == null) {
            createdAt = now;
        }

        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}