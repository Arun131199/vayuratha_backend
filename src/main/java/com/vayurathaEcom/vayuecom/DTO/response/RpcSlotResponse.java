package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcSlotResponse {
    private Long id;
    private String batchName;
    private LocalDate batchDate;
    private String batchDay;
    private Integer maxStudents;
    private Integer bookedStudents;
    private Integer availableSeats;
    private String status;
}