package com.vayurathaEcom.vayuecom.enums;

public enum EnrollmentStatus {
    //when user applied
    PENDING,
    //when user declined to join
    REJECTED,
    //verifying the user
    UNDER_REVIEW,
    //after the payment
    PAYMENT_APPROVED,
    //after review to the paymet
    PAYMENT_PENDING,
    //confirmed the slot
    ENROLLED
}
