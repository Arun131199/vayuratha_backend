package com.vayurathaEcom.vayuecom.security;

/** Extra data read from the token, kept in Authentication#getDetails(). */
public record TokenDetails(Long userId, String userType) {}
