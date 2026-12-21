package com.vayurathaEcom.vayuecom.DTO.rpto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class RptoDtos {
    private RptoDtos() {}

    public record RptoRequest(String name, String approvalNumber, String address, String city, String state,
                              String postalCode, String phone, String mapUrl, Double latitude, Double longitude,
                              BigDecimal fee, BigDecimal initialAmount, Boolean active, Boolean removeImage) {}

    /** What customers see. The app works out the distance itself, so their location is never sent to us. */
    public record RptoView(Long id, String name, String approvalNumber, String address, String city, String state,
                           String postalCode, String phone, String imageUrl, String mapUrl, Double latitude, Double longitude,
                           BigDecimal fee, BigDecimal initialAmount, int availableBatches, LocalDate nextBatchDate) {}

    /** A customer's own paid RPC booking, with what is still to pay. */
    public record MyRpcBooking(String enrollmentId, String studentName, String status, BigDecimal totalFee,
                               BigDecimal amountPaid, BigDecimal balance, Long slotId, String batchName,
                               LocalDate batchDate, RptoView rpto) {}
}
