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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ScoreCouponServiceImpl {

    private static final String COUPON_PREFIX = "Vayuratha";
    private static final int DEFAULT_VALIDITY_DAYS = 30;

    private static final Map<Integer, Integer> MAX_USERS_BY_DISCOUNT = Map.of(
            25, 50,
            30, 50,
            35, 50,
            40, 50,
            45, 50,
            50, 10
    );

    private final ScoreCouponRepository coupons;
    private final com.vayurathaEcom.vayuecom.repository.mobiletest.ArchivedCouponCodeRepository archivedCodes;

    @Value("${mobiletest.coupon.tiers:100:50,90:45,80:40,70:35,60:30,50:25}")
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

    public int maxUsersForDiscount(int discountPercent) {
        return MAX_USERS_BY_DISCOUNT.getOrDefault(discountPercent, 50);
    }

    @Transactional
    public Optional<ScoreCoupon> issueIfEligible(Long userId, Long attemptId, double percentage) {
        int discount = discountFor(percentage);
        if (discount <= 0) {
            return Optional.empty();
        }

        String fixedCode = buildFixedCode(discount);
        String normalizedCode = normalize(fixedCode);
        boolean alreadyIssuedToUser = coupons.findByUserIdOrderByIdDesc(userId).stream()
                .anyMatch(c -> normalize(c.getCode()).equals(normalizedCode));
        if (alreadyIssuedToUser) {
            return Optional.empty();
        }
        int maxAllowedUsers = maxUsersForDiscount(discount);
        long currentIssuedCount = coupons.countByCodeIgnoreCase(fixedCode);
        if (currentIssuedCount >= maxAllowedUsers) {
            return Optional.empty();
        }

        int days = validityDays > 0 ? validityDays : DEFAULT_VALIDITY_DAYS;

        ScoreCoupon coupon = new ScoreCoupon();
        coupon.setCode(fixedCode);
        coupon.setUserId(userId);
        coupon.setAttemptId(attemptId);
        coupon.setDiscountPercent(discount);
        coupon.setUsed(false);
        coupon.setExpiresAt(Instant.now().plus(days, ChronoUnit.DAYS));
        return Optional.of(coupons.save(coupon));
    }

    public Optional<ScoreCoupon> findByCode(String code) {
        return code == null ? Optional.empty() : coupons.findByCode(code.trim());
    }

    @Transactional(readOnly = true)
    public List<CouponInfo> myCoupons(Long userId) {
        return coupons.findByUserIdOrderByIdDesc(userId).stream()
                .map(c -> new CouponInfo(c.getCode(), c.getDiscountPercent(), c.getExpiresAt(), c.getUsed()))
                .toList();
    }

    /**
     * Does this customer hold this code, unused and not expired? Never throws: a throw from a
     * transactional method would mark the caller's transaction rollback-only.
     */
    public boolean holdsValid(Long userId, String code) {
        if (userId == null || code == null || code.isBlank()) return false;
        String normalized = normalize(code);
        Instant now = Instant.now();
        return coupons.findByUserIdOrderByIdDesc(userId).stream()
                .filter(x -> normalize(x.getCode()).equals(normalized))
                .findFirst()
                .map(c -> !Boolean.TRUE.equals(c.getUsed()) && c.getExpiresAt().isAfter(now))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public CouponInfo validate(Long userId, String code) {
        String normalized = normalize(code);
        ScoreCoupon c = coupons.findByUserIdOrderByIdDesc(userId).stream()
                .filter(x -> normalize(x.getCode()).equals(normalized))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No Coupon found"));

        if (Boolean.TRUE.equals(c.getUsed())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Coupon already used and expired");
        }
        if (!c.getExpiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Coupon expired (30-day validity ended)");
        }
        return new CouponInfo(c.getCode(), c.getDiscountPercent(), c.getExpiresAt(), false);
    }

    @Transactional
    public int consume(Long userId, String code) {
        if (userId == null || code == null || code.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coupon invalid / used / expired");
        }

        String normalized = normalize(code);
        Instant now = Instant.now();

        ScoreCoupon target = coupons.findByUserIdOrderByIdDesc(userId).stream()
                .filter(x -> normalize(x.getCode()).equals(normalized))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No Coupon found"));

        if (Boolean.TRUE.equals(target.getUsed())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Coupon already used and expired");
        }
        if (!target.getExpiresAt().isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.GONE, "Coupon expired");
        }

        int updatedRows = coupons.markUsed(target.getCode(), userId, now);
        if (updatedRows == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Coupon already used or expired");
        }
        return target.getDiscountPercent();
    }

    public record CouponUsageStat(
            String code,
            int discountPercent,
            long issuedCount,
            long usedCount,
            long activeCount,
            int maxUserLimit,
            int remainingQuota
    ) {}

    /** Usage stats split by archive state: archived codes are hidden from the default report. */
    @Transactional(readOnly = true)
    public List<CouponUsageStat> getCouponUsageStats(boolean archived) {
        java.util.Set<String> archivedSet = archivedCodes.findAll().stream()
                .map(com.vayurathaEcom.vayuecom.enitity.ArchivedCouponCode::getCode)
                .collect(java.util.stream.Collectors.toSet());
        return getCouponUsageStats().stream()
                .filter(stat -> archivedSet.contains(stat.code()) == archived)
                .toList();
    }

    @Transactional
    public int archiveCouponCodes(List<String> codes, String archivedBy) {
        int count = 0;
        for (String raw : codes == null ? List.<String>of() : codes) {
            if (raw == null || raw.isBlank()) continue;
            String code = raw.trim();
            if (archivedCodes.existsByCode(code)) continue;
            archivedCodes.save(com.vayurathaEcom.vayuecom.enitity.ArchivedCouponCode.builder()
                    .code(code)
                    .archivedAt(java.time.LocalDateTime.now())
                    .archivedBy(archivedBy)
                    .build());
            count++;
        }
        return count;
    }

    @Transactional
    public void restoreCouponCode(String code) {
        archivedCodes.deleteByCode(code);
    }

    @Transactional(readOnly = true)
    public List<CouponUsageStat> getCouponUsageStats() {
        Instant now = Instant.now();
        return coupons.findCouponUsageStats(now).stream()
                .map(row -> {
                    String code = String.valueOf(row[0]);
                    int discount = row[1] != null ? ((Number) row[1]).intValue() : 0;
                    long issued = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                    long used = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                    long active = row[4] != null ? ((Number) row[4]).longValue() : 0L;
                    int maxLimit = maxUsersForDiscount(discount);
                    int remaining = Math.max(0, maxLimit - (int) issued);
                    return new CouponUsageStat(
                            code,
                            discount,
                            issued,
                            used,
                            active,
                            maxLimit,
                            remaining
                    );
                })
                .toList();
    }

    /**
     * A code the mobile test gives out (one per score tier, e.g. Vayuratha25), or one already given to someone.
     * A dashboard coupon with the same code would take its place at checkout, so it is not allowed.
     */
    public boolean isTestRewardCode(String code) {
        if (code == null || code.isBlank()) return false;
        String c = code.trim();
        boolean tierCode = tiers.stream().anyMatch(t -> buildFixedCode(t[1]).equalsIgnoreCase(c));
        return tierCode || coupons.existsByCodeIgnoreCase(c);
    }

    private String buildFixedCode(int discountPercent) {
        return COUPON_PREFIX + discountPercent;
    }

    private String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }
}