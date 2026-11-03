package com.vayurathaEcom.vayuecom.service;


public interface ReferralService {
    public String getOrCreateCode(Long userId);
    public void applyReferral(Long newUserId,String code);
    public long getReferralCount(Long userId);
}
