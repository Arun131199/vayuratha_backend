package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "rpc_remarks", schema = "ecom")
public class RpcRemark {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rpc_enrollment_id", nullable = false)
    private RpcEnroll rpcEnroll;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_user_id", nullable = false)
    private CompanyUser addedBy;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String remark;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
    }
}