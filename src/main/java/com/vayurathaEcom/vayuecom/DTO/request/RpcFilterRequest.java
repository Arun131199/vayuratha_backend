package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import lombok.Data;

@Data
public class RpcFilterRequest {
    private String age;
    private String gender;
    private String city;
    private String state;
    private String country;
    private EnrollmentStatus status;
}
