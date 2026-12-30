package com.vayurathaEcom.vayuecom.enitity.meta;

import jakarta.persistence.*;
import lombok.*;

/** A lead form of the Facebook page. Leads come in only from enabled forms. */
@Entity
@Table(name = "meta_forms", schema = "ecom")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetaForm {
    @Id
    @Column(length = 40)
    private String id;
    @Column(length = 300)
    private String name;
    @Column(length = 30)
    private String status;
    @Column(nullable = false)
    private boolean enabled;
}
