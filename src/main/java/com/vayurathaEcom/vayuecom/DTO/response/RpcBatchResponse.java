package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcBatchResponse {
    private Long id;
    private Long rptoId;
    private String rptoName;
    private String batchName;
    private LocalDate batchDate;
    private String batchDay;
    private Integer maxStudents;
    private Integer bookedStudents;
    private Integer availableSeats;
    private String status;
    private boolean past;
}