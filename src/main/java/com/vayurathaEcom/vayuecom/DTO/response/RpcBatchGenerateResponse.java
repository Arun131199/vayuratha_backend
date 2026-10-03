package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.*;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RpcBatchGenerateResponse {

    private int created;

    private int skipped;

    private List<LocalDate> createdDates;
}