package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.enitity.ReferralCodeEntity;
import com.vayurathaEcom.vayuecom.enitity.ReferralEntity;
import com.vayurathaEcom.vayuecom.repository.ReferralCodeRepository;
import com.vayurathaEcom.vayuecom.repository.ReferralRepository;
import com.vayurathaEcom.vayuecom.service.ReferralService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

@Service
@RequiredArgsConstructor
public class ReferralServiceImpl implements ReferralService {
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private final SecureRandom random = new SecureRandom();

    private final ReferralCodeRepository referralCodeRepository;
    private final ReferralRepository referralRepository;

    @Transactional
    public String getOrCreateCode(Long userId) {
        return referralCodeRepository.findByUserId(userId)
                .map(ReferralCodeEntity::getCode)
                .orElseGet(() -> {
                    String code = generateUniqueCode();
                    referralCodeRepository.save(
                            ReferralCodeEntity.builder().userId(userId).code(code).build());
                    return code;
                });
    }

    public long getReferralCount(Long userId) {
        return referralRepository.countByReferrerId(userId);
    }

    @Transactional
    public void applyReferral(Long newUserId, String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Referral code is required");
        }
        if (referralRepository.existsByReferredUserId(newUserId)) {
            throw new IllegalStateException("Referral already applied for this user");
        }

        ReferralCodeEntity referrerCode = referralCodeRepository
                .findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> new IllegalArgumentException("Invalid referral code"));

        if (referrerCode.getUserId().equals(newUserId)) {
            throw new IllegalArgumentException("You cannot use your own referral code");
        }

        referralRepository.save(ReferralEntity.builder()
                .referrerId(referrerCode.getUserId())
                .referredUserId(newUserId)
                .build());
    }

    private String generateUniqueCode() {
        String code;
        do {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                sb.append(CHARS.charAt(random.nextInt(CHARS.length())));
            }
            code = sb.toString();
        } while (referralCodeRepository.existsByCode(code));
        return code;
    }

}
