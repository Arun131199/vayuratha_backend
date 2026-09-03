package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Embeddable
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ClientInfo {
    @Column(name = "client_company")
    private String company;

    @Column(name = "client_contact_person")
    private String contactPerson;

    @Column(name = "client_phone")
    private String phone;

    @Column(name = "client_email")
    private String email;
}
