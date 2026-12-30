package com.vayurathaEcom.vayuecom.service.coupon;

import com.vayurathaEcom.vayuecom.DTO.coupon.CouponDtos.*;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enitity.coupon.CouponRedemption;
import com.vayurathaEcom.vayuecom.enitity.coupon.PromoCoupon;
import com.vayurathaEcom.vayuecom.enitity.coupon.WelcomeOfferSeen;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.repository.coupon.CouponRedemptionRepository;
import com.vayurathaEcom.vayuecom.repository.coupon.PromoCouponRepository;
import com.vayurathaEcom.vayuecom.repository.coupon.WelcomeOfferSeenRepository;
import com.vayurathaEcom.vayuecom.service.mobiletest.ScoreCouponServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Coupons staff add in the dashboard (RPC, course, service and product), and the app's first-time
 * welcome popup. The price after the coupon is always worked out here, never taken from the app.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PromoCouponService {

    public static final String RPC = "RPC";
    public static final String COURSE = "COURSE";
    public static final String SERVICE = "SERVICE";
    public static final String PRODUCT = "PRODUCT";
    public static final List<String> TARGETS = List.of(RPC, COURSE, SERVICE, PRODUCT);

    private static final Map<String, String> TARGET_NAMES = Map.of(
            RPC, "RPC training", COURSE, "courses", SERVICE, "services", PRODUCT, "products");

    private final PromoCouponRepository coupons;
    private final CouponRedemptionRepository redemptions;
    private final WelcomeOfferSeenRepository seen;
    private final UserRepository users;
    private final ScoreCouponServiceImpl scoreCoupons;

    /** The price after a coupon, worked out on the server. */
    public record Quote(Long couponId, String code, String title, String target,
                        BigDecimal original, BigDecimal discount, BigDecimal finalAmount) { }

    // ---------------------------------------------------------------- checking a code

    public boolean isPromoCode(String code) {
        return code != null && !code.isBlank() && coupons.findByCodeIgnoreCase(code.trim()).isPresent();
    }

    /**
     * Should this code be read as the dashboard coupon? A dashboard coupon may share its code with a
     * mobile-test reward (e.g. VAYURATHA50). Then a customer who holds that reward, unused and valid,
     * gets the reward on a course or product; everyone else (and every RPC / service booking) gets
     * the dashboard coupon.
     */
    public boolean usesPromo(Long userId, String code, String target) {
        if (!isPromoCode(code)) return false;
        String what = normaliseTarget(target);
        if ((COURSE.equals(what) || PRODUCT.equals(what)) && holdsTestReward(userId, code)) return false;
        return true;
    }

    /** RPC booked together with a course: a coupon made only for courses works on that booking too. */
    public String targetFor(String code, boolean withCourse) {
        if (!withCourse || code == null) return RPC;
        return coupons.findByCodeIgnoreCase(code.trim()).map(PromoCouponService::targets)
                .filter(t -> !t.contains(RPC) && t.contains(COURSE)).isPresent() ? COURSE : RPC;
    }

    private boolean holdsTestReward(Long userId, String code) {
        return userId != null && scoreCoupons.holdsValid(userId, code.trim());
    }

    /**
     * Checks the coupon for this user and price, and returns the price after it. Throws with a message the user can read.
     * Not @Transactional on purpose: a refused coupon must not mark the caller's payment transaction as failed.
     */
    public Quote quote(Long userId, String code, String target, BigDecimal amount) {
        if (code == null || code.isBlank()) throw bad(HttpStatus.BAD_REQUEST, "Please enter a coupon code");
        String what = normaliseTarget(target);
        PromoCoupon c = coupons.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> bad(HttpStatus.NOT_FOUND, "This coupon code is not valid"));
        LocalDateTime now = now();
        if (!c.isActive()) throw bad(HttpStatus.GONE, "This coupon is no longer available");
        if (c.getStartsAt() != null && now.isBefore(c.getStartsAt())) throw bad(HttpStatus.BAD_REQUEST, "This coupon can't be used yet");
        if (c.getExpiresAt() != null && now.isAfter(c.getExpiresAt())) throw bad(HttpStatus.GONE, "This coupon has expired");
        if (!targets(c).contains(what)) {
            throw bad(HttpStatus.BAD_REQUEST, "This coupon can't be used for " + TARGET_NAMES.get(what));
        }
        if (amount == null || amount.signum() <= 0) throw bad(HttpStatus.BAD_REQUEST, "There is nothing to pay");
        if (c.getMinAmount() != null && amount.compareTo(c.getMinAmount()) < 0) {
            throw bad(HttpStatus.BAD_REQUEST, "This coupon works on ₹" + plain(c.getMinAmount()) + " or more");
        }
        if (userId == null) throw bad(HttpStatus.UNAUTHORIZED, "Please log in to use a coupon");
        if (redemptions.countByCouponIdAndUserIdAndStatus(c.getId(), userId, CouponRedemption.USED) >= perUserLimit(c)) {
            throw bad(HttpStatus.CONFLICT, "You have already used this coupon");
        }
        if (c.getUsageLimit() != null
                && redemptions.countByCouponIdAndStatus(c.getId(), CouponRedemption.USED) >= c.getUsageLimit()) {
            throw bad(HttpStatus.CONFLICT, "This coupon has been fully used");
        }
        BigDecimal discount = discountFor(c, amount);
        return new Quote(c.getId(), c.getCode(), c.getTitle(), what, amount, discount, amount.subtract(discount));
    }

    /**
     * For the app's coupon box. A dashboard coupon first; otherwise the user's mobile-test coupon,
     * which works on courses and products as before.
     */
    @Transactional(readOnly = true)
    public QuoteView check(Long userId, CheckRequest request) {
        String code = request.code() == null ? "" : request.code().trim();
        String what = normaliseTarget(request.target());
        BigDecimal amount = request.amount() == null ? BigDecimal.ZERO : request.amount();
        if (!usesPromo(userId, code, what) && (COURSE.equals(what) || PRODUCT.equals(what))) {
            var info = scoreCoupons.validate(userId, code);
            BigDecimal discount = amount.multiply(BigDecimal.valueOf(info.discountPercent()))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP).min(amount);
            return new QuoteView(info.code(), info.discountPercent() + "% off", what, amount, discount,
                    amount.subtract(discount), info.discountPercent() + "% off applied");
        }
        if (RPC.equals(what)) what = targetFor(code, Boolean.TRUE.equals(request.withCourse()));
        Quote q = quote(userId, code, what, amount);
        return new QuoteView(q.code(), q.title(), q.target(), q.original(), q.discount(), q.finalAmount(),
                "You save ₹" + plain(q.discount()));
    }

    // ---------------------------------------------------------------- recording a use

    /** The coupon goes on a payment order that isn't paid yet. */
    @Transactional
    public void reserve(Quote q, Long userId, String referenceId, String razorpayOrderId) {
        CouponRedemption r = redemptions.findByRazorpayOrderId(razorpayOrderId).orElseGet(CouponRedemption::new);
        fill(r, q, userId, referenceId);
        r.setRazorpayOrderId(razorpayOrderId);
        r.setStatus(CouponRedemption.PENDING);
        redemptions.save(r);
    }

    /** The order with a coupon was paid: the coupon counts as used now. Safe to call twice. */
    @Transactional
    public Optional<CouponRedemption> markPaid(String razorpayOrderId, String paymentId, String referenceId) {
        if (razorpayOrderId == null) return Optional.empty();
        return redemptions.findByRazorpayOrderId(razorpayOrderId).map(r -> {
            if (!CouponRedemption.USED.equals(r.getStatus())) {
                r.setStatus(CouponRedemption.USED);
                r.setUsedAt(now());
            }
            if (paymentId != null) r.setPaymentId(paymentId);
            if (referenceId != null && r.getReferenceId() == null) r.setReferenceId(referenceId);
            return redemptions.save(r);
        });
    }

    /** The coupon on a payment order, if there is one (used or not). */
    @Transactional(readOnly = true)
    public Optional<CouponRedemption> forOrder(String razorpayOrderId) {
        return razorpayOrderId == null ? Optional.empty() : redemptions.findByRazorpayOrderId(razorpayOrderId);
    }

    /** The paid coupon use behind a Razorpay order or payment id, if any. */
    @Transactional(readOnly = true)
    public Optional<CouponRedemption> usedForPayment(String paymentRef) {
        String pay = blankToNull(paymentRef);
        return pay == null ? Optional.empty() : redemptions.findUsedFor(null, pay).stream().findFirst();
    }

    /** Links a coupon use to the booking made after the payment. */
    @Transactional
    public void attachReference(Long redemptionId, String referenceId) {
        redemptions.findById(redemptionId).ifPresent(r -> {
            if (r.getReferenceId() == null) {
                r.setReferenceId(referenceId);
                redemptions.save(r);
            }
        });
    }

    /** Used straight away, when the money was already checked (product orders). */
    @Transactional
    public void recordUsed(Quote q, Long userId, String referenceId, String paymentId) {
        CouponRedemption r = new CouponRedemption();
        fill(r, q, userId, referenceId);
        r.setPaymentId(paymentId);
        r.setStatus(CouponRedemption.USED);
        r.setUsedAt(now());
        redemptions.save(r);
    }

    private void fill(CouponRedemption r, Quote q, Long userId, String referenceId) {
        r.setCouponId(q.couponId());
        r.setCode(q.code());
        r.setUserId(userId);
        r.setTarget(q.target());
        r.setReferenceId(referenceId);
        r.setOriginalAmount(q.original());
        r.setDiscountAmount(q.discount());
        r.setFinalAmount(q.finalAmount());
    }

    // ---------------------------------------------------------------- welcome popup

    @Transactional(readOnly = true)
    public Optional<WelcomeOffer> welcomeFor(Long userId) {
        if (userId == null) return Optional.empty();
        PromoCoupon c = coupons.findFirstByWelcomeOfferTrueAndActiveTrueOrderByIdDesc().orElse(null);
        if (c == null) return Optional.empty();
        LocalDateTime now = now();
        if (c.getExpiresAt() != null && now.isAfter(c.getExpiresAt())) return Optional.empty();
        if (c.getStartsAt() != null && now.isBefore(c.getStartsAt())) return Optional.empty();
        if (seen.findByUserIdAndCouponId(userId, c.getId()).isPresent()) return Optional.empty();
        if (redemptions.countByCouponIdAndUserIdAndStatus(c.getId(), userId, CouponRedemption.USED) > 0) return Optional.empty();
        if (c.getUsageLimit() != null
                && redemptions.countByCouponIdAndStatus(c.getId(), CouponRedemption.USED) >= c.getUsageLimit()) {
            return Optional.empty();
        }
        if (c.isNewUsersOnly()) {
            User user = users.findById(userId).orElse(null);
            LocalDateTime since = c.getWelcomeSince() != null ? c.getWelcomeSince() : c.getCreatedAt();
            if (user == null || user.getCreatedAt() == null || since == null || user.getCreatedAt().isBefore(since)) {
                return Optional.empty();
            }
        }
        return Optional.of(new WelcomeOffer(c.getId(), c.getCode(), c.getTitle(), c.getDescription(),
                discountText(c), targets(c), c.getExpiresAt()));
    }

    @Transactional
    public void markSeen(Long userId, Long couponId, boolean claimed) {
        if (userId == null || couponId == null || coupons.findById(couponId).isEmpty()) return;
        WelcomeOfferSeen row = seen.findByUserIdAndCouponId(userId, couponId).orElseGet(() ->
                WelcomeOfferSeen.builder().userId(userId).couponId(couponId).seenAt(now()).build());
        if (claimed) row.setClaimed(true);
        try {
            seen.save(row);
        } catch (DataIntegrityViolationException alreadySaved) {
            // the app sent it twice at the same moment
        }
    }

    // ---------------------------------------------------------------- home banner

    private static final int MAX_HOME_OFFERS = 5;

    /**
     * Offers for the Home banner that this customer can still use, the one ending first on top.
     * Guests (no user id) see them too. Only coupons staff marked "Show on Home" are ever returned.
     */
    @Transactional(readOnly = true)
    public List<HomeOffer> homeOffers(Long userId) {
        LocalDateTime now = now();
        return coupons.findByShowOnHomeTrueAndActiveTrue().stream()
                .filter(c -> c.getStartsAt() == null || !now.isBefore(c.getStartsAt()))
                .filter(c -> c.getExpiresAt() == null || now.isBefore(c.getExpiresAt()))
                .filter(c -> c.getUsageLimit() == null
                        || redemptions.countByCouponIdAndStatus(c.getId(), CouponRedemption.USED) < c.getUsageLimit())
                .filter(c -> userId == null || redemptions.countByCouponIdAndUserIdAndStatus(
                        c.getId(), userId, CouponRedemption.USED) < perUserLimit(c))
                .sorted(Comparator.comparing(PromoCoupon::getExpiresAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(PromoCoupon::getId, Comparator.reverseOrder()))
                .limit(MAX_HOME_OFFERS)
                .map(c -> new HomeOffer(c.getId(), c.getCode(), c.getTitle(), c.getDiscountType(), c.getDiscountValue(),
                        c.getMaxDiscount(), c.getMinAmount(), targets(c),
                        c.getExpiresAt() == null ? null : Duration.between(now, c.getExpiresAt()).toSeconds()))
                .toList();
    }

    private static int perUserLimit(PromoCoupon c) {
        return c.getPerUserLimit() == null ? 1 : Math.max(1, c.getPerUserLimit());
    }

    // ---------------------------------------------------------------- dashboard

    @Transactional(readOnly = true)
    public List<CouponView> list() {
        return coupons.findAllByOrderByIdDesc().stream().map(this::view).toList();
    }

    @Transactional
    public CouponView create(CouponRequest req, String by) {
        PromoCoupon c = new PromoCoupon();
        apply(c, req, true);
        c.setCreatedBy(by);
        if (coupons.findByCodeIgnoreCase(c.getCode()).isPresent()) {
            throw bad(HttpStatus.CONFLICT, "A coupon with this code already exists");
        }
        PromoCoupon saved = coupons.save(c);
        keepOneWelcomeOffer(saved);
        return view(saved);
    }

    @Transactional
    public CouponView update(Long id, CouponRequest req) {
        PromoCoupon c = coupons.findById(id).orElseThrow(() -> bad(HttpStatus.NOT_FOUND, "Coupon not found"));
        boolean wasWelcome = c.isWelcomeOffer();
        apply(c, req, false);
        if (coupons.existsByCodeIgnoreCaseAndIdNot(c.getCode(), id)) {
            throw bad(HttpStatus.CONFLICT, "A coupon with this code already exists");
        }
        if (c.isWelcomeOffer() && !wasWelcome) c.setWelcomeSince(LocalDateTime.now());
        PromoCoupon saved = coupons.save(c);
        keepOneWelcomeOffer(saved);
        return view(saved);
    }

    @Transactional
    public void delete(Long id) {
        PromoCoupon c = coupons.findById(id).orElseThrow(() -> bad(HttpStatus.NOT_FOUND, "Coupon not found"));
        long used = redemptions.countByCouponIdAndStatus(id, CouponRedemption.USED);
        if (used > 0) {
            throw bad(HttpStatus.CONFLICT, "This coupon was used " + used + " time(s), so it can't be deleted. Turn it off instead.");
        }
        coupons.delete(c);
    }

    @Transactional(readOnly = true)
    public List<RedemptionView> usage() {
        return views(redemptions.findByStatusOrderByUsedAtDesc(CouponRedemption.USED));
    }

    /** The coupon used on one booking / order, by its id or its Razorpay order / payment id. */
    @Transactional(readOnly = true)
    public Optional<RedemptionView> usageFor(String referenceId, String paymentRef) {
        String ref = blankToNull(referenceId), pay = blankToNull(paymentRef);
        if (ref == null && pay == null) return Optional.empty();
        return views(redemptions.findUsedFor(ref, pay)).stream().findFirst();
    }

    /** Each user's first coupon use, for the app users list. */
    @Transactional(readOnly = true)
    public Map<Long, RedemptionView> firstUseByUsers(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();
        Map<Long, RedemptionView> first = new LinkedHashMap<>();
        for (RedemptionView v : views(redemptions.findUsedByUsers(userIds))) {
            first.putIfAbsent(v.userId(), v);
        }
        return first;
    }

    private List<RedemptionView> views(List<CouponRedemption> rows) {
        Map<Long, User> byId = users.findAllById(rows.stream().map(CouponRedemption::getUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        return rows.stream().map(r -> {
            User u = r.getUserId() == null ? null : byId.get(r.getUserId());
            return new RedemptionView(r.getId(), r.getCode(), r.getTarget(), r.getReferenceId(), r.getRazorpayOrderId(),
                    r.getPaymentId(), r.getUserId(), u == null ? null : u.getName(), u == null ? null : u.getMobile(),
                    r.getOriginalAmount(), r.getDiscountAmount(), r.getFinalAmount(), r.getUsedAt());
        }).toList();
    }

    private void keepOneWelcomeOffer(PromoCoupon saved) {
        if (saved.isWelcomeOffer()) coupons.clearOtherWelcomeOffers(saved.getId());
    }

    private void apply(PromoCoupon c, CouponRequest req, boolean creating) {
        if (req == null) throw bad(HttpStatus.BAD_REQUEST, "Please fill in the coupon");
        String code = req.code() == null ? "" : req.code().trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9_-]{3,40}")) {
            throw bad(HttpStatus.BAD_REQUEST, "Code must be 3 to 40 letters or numbers (no spaces)");
        }
        // A code may match a mobile-test reward (e.g. VAYURATHA50): see usesPromo for which one a customer gets
        String title = req.title() == null ? "" : req.title().trim();
        if (title.isEmpty() || title.length() > 120) throw bad(HttpStatus.BAD_REQUEST, "Please give a title (up to 120 letters)");
        String type = req.discountType() == null ? "" : req.discountType().trim().toUpperCase(Locale.ROOT);
        if (!PromoCoupon.PERCENT.equals(type) && !PromoCoupon.FLAT.equals(type)) {
            throw bad(HttpStatus.BAD_REQUEST, "Pick percent or flat amount");
        }
        BigDecimal value = req.discountValue();
        if (value == null || value.signum() <= 0) throw bad(HttpStatus.BAD_REQUEST, "Discount must be more than 0");
        if (PromoCoupon.PERCENT.equals(type) && value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw bad(HttpStatus.BAD_REQUEST, "Percent discount can't be more than 100");
        }
        if (req.maxDiscount() != null && req.maxDiscount().signum() <= 0) throw bad(HttpStatus.BAD_REQUEST, "Max discount must be more than 0");
        if (req.minAmount() != null && req.minAmount().signum() < 0) throw bad(HttpStatus.BAD_REQUEST, "Minimum amount can't be negative");
        List<String> targets = req.appliesTo() == null ? List.of() : req.appliesTo().stream()
                .filter(Objects::nonNull).map(t -> t.trim().toUpperCase(Locale.ROOT)).distinct().toList();
        if (targets.isEmpty() || !TARGETS.containsAll(targets)) {
            throw bad(HttpStatus.BAD_REQUEST, "Pick where the coupon works: RPC, course, service or product");
        }
        if (req.startsAt() != null && req.expiresAt() != null && !req.expiresAt().isAfter(req.startsAt())) {
            throw bad(HttpStatus.BAD_REQUEST, "End date must be after the start date");
        }
        if (req.usageLimit() != null && req.usageLimit() < 1) throw bad(HttpStatus.BAD_REQUEST, "Total uses must be at least 1");
        if (req.perUserLimit() != null && req.perUserLimit() < 1) throw bad(HttpStatus.BAD_REQUEST, "Uses per user must be at least 1");
        String desc = req.description() == null ? null : req.description().trim();
        if (desc != null && desc.length() > 500) throw bad(HttpStatus.BAD_REQUEST, "Description can be up to 500 letters");
        String ref = req.razorpayRef() == null ? null : req.razorpayRef().trim();
        if (ref != null && ref.length() > 80) throw bad(HttpStatus.BAD_REQUEST, "Razorpay reference can be up to 80 letters");

        c.setCode(code);
        c.setTitle(title);
        c.setDescription(desc == null || desc.isEmpty() ? null : desc);
        c.setDiscountType(type);
        c.setDiscountValue(value);
        c.setMaxDiscount(PromoCoupon.PERCENT.equals(type) ? req.maxDiscount() : null);
        c.setMinAmount(req.minAmount());
        c.setAppliesTo(String.join(",", targets));
        c.setStartsAt(req.startsAt());
        c.setExpiresAt(req.expiresAt());
        c.setUsageLimit(req.usageLimit());
        c.setPerUserLimit(req.perUserLimit() == null ? 1 : req.perUserLimit());
        c.setRazorpayRef(ref == null || ref.isEmpty() ? null : ref);
        c.setActive(req.active() == null || req.active());
        c.setNewUsersOnly(req.newUsersOnly() == null || req.newUsersOnly());
        boolean welcome = Boolean.TRUE.equals(req.welcomeOffer());
        // same clock as the user's sign-up time
        if (creating && welcome) c.setWelcomeSince(LocalDateTime.now());
        c.setWelcomeOffer(welcome);
        // left out by an older dashboard: keep what it was
        if (req.showOnHome() != null) c.setShowOnHome(req.showOnHome());
    }

    private CouponView view(PromoCoupon c) {
        return new CouponView(c.getId(), c.getCode(), c.getTitle(), c.getDescription(), c.getDiscountType(),
                c.getDiscountValue(), c.getMaxDiscount(), c.getMinAmount(), targets(c), c.isWelcomeOffer(),
                c.isNewUsersOnly(), c.isShowOnHome(), c.isActive(), c.getStartsAt(), c.getExpiresAt(), c.getUsageLimit(),
                c.getPerUserLimit(), c.getRazorpayRef(),
                redemptions.countByCouponIdAndStatus(c.getId(), CouponRedemption.USED),
                c.getCreatedBy(), c.getCreatedAt());
    }

    // ---------------------------------------------------------------- helpers

    static BigDecimal discountFor(PromoCoupon c, BigDecimal amount) {
        BigDecimal d = PromoCoupon.PERCENT.equals(c.getDiscountType())
                ? amount.multiply(c.getDiscountValue()).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                : c.getDiscountValue().setScale(0, RoundingMode.HALF_UP);
        if (c.getMaxDiscount() != null) d = d.min(c.getMaxDiscount());
        return d.min(amount).max(BigDecimal.ZERO);
    }

    private static String discountText(PromoCoupon c) {
        String off = PromoCoupon.PERCENT.equals(c.getDiscountType())
                ? plain(c.getDiscountValue()) + "% OFF"
                : "₹" + plain(c.getDiscountValue()) + " OFF";
        return c.getMaxDiscount() != null ? off + " (up to ₹" + plain(c.getMaxDiscount()) + ")" : off;
    }

    private static List<String> targets(PromoCoupon c) {
        return c.getAppliesTo() == null ? List.of() : Arrays.stream(c.getAppliesTo().split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static String normaliseTarget(String target) {
        String t = target == null ? "" : target.trim().toUpperCase(Locale.ROOT);
        if (!TARGETS.contains(t)) throw bad(HttpStatus.BAD_REQUEST, "Unknown checkout type");
        return t;
    }

    private static String plain(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
    }

    private static ResponseStatusException bad(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
