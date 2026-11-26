package com.vayurathaEcom.vayuecom.service.mobiletest;

import com.vayurathaEcom.vayuecom.DTO.mobiletest.MobileTestDtos.CouponInfo;
import com.vayurathaEcom.vayuecom.enitity.ScoreCoupon;
import com.vayurathaEcom.vayuecom.repository.mobiletest.ScoreCouponRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ScoreCouponServiceImpl {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final ScoreCouponRepository coupons;

    @Value("${mobiletest.coupon.tiers:100:50,80:30,60:20,40:10}")
    private String tiersRaw;

    @Value("${mobiletest.coupon.validity-days:30}")
    private int validityDays;

    private List<int[]> tiers;

    @PostConstruct
    void init() {
        tiers = Arrays.stream(tiersRaw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    String[] parts = s.split(":");
                    return new int[]{Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())};
                })
                .sorted((a, b) -> Integer.compare(b[0], a[0]))
                .toList();
    }

    public int discountFor(double percentage) {
        for (int[] tier : tiers) {
            if (percentage >= tier[0]) {
                return tier[1];
            }
        }
        return 0;
    }

    @Transactional
    public Optional<ScoreCoupon> issueIfEligible(Long userId, Long attemptId, double percentage) {
        int discount = discountFor(percentage);
        if (discount <= 0) {
            return Optional.empty();
        }

        ScoreCoupon coupon = new ScoreCoupon();
        coupon.setCode(generateUniqueCode());
        coupon.setUserId(userId);
        coupon.setAttemptId(attemptId);
        coupon.setDiscountPercent(discount);
        coupon.setExpiresAt(Instant.now().plus(validityDays, ChronoUnit.DAYS));
        return Optional.of(coupons.save(coupon));
    }

    public Optional<ScoreCoupon> findByCode(String code) {
        return code == null ? Optional.empty() : coupons.findByCode(code);
    }

    @Transactional(readOnly = true)
    public List<CouponInfo> myCoupons(Long userId) {
        return coupons.findByUserIdOrderByIdDesc(userId).stream()
                .map(c -> new CouponInfo(c.getCode(), c.getDiscountPercent(), c.getExpiresAt(), c.getUsed()))
                .toList();
    }

    @Transactional(readOnly = true)
    public CouponInfo validate(Long userId, String code) {
        ScoreCoupon c = coupons.findByCode(normalize(code))
                .filter(x -> x.getUserId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No Coupon found"));
        if (c.getUsed()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Coupon already used");
        }
        if (c.getExpiresAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Coupon already expired");
        }
        return new CouponInfo(c.getCode(), c.getDiscountPercent(), c.getExpiresAt(), false);
    }


    @Transactional
    public int consume(Long userId, String code) {
        String normalized = normalize(code);
        int rows = coupons.markUsed(normalized, userId, Instant.now());
        if (rows == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coupon invalid / used / expired");
        }
        return coupons.findByCode(normalized).orElseThrow().getDiscountPercent();
    }

    private String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("VT");
            for (int i = 0; i < 8; i++) {
                sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            String code = sb.toString();
            if (!coupons.existsByCode(code)) {
                return code;
            }
        }
        throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "can't generate coupon code");
    }
}