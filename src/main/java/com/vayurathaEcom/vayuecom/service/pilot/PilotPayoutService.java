package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotPayoutDtos.*;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotBonus;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayout;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayoutAccount;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotBonusRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotPayoutAccountRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotPayoutJobRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotPayoutRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import lombok.extern.slf4j.Slf4j;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class PilotPayoutService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal MIN_PAYOUT = BigDecimal.ONE;

    private static final String PAN_RE = "^[A-Z]{5}[0-9]{4}[A-Z]$";
    private static final String IFSC_RE = "^[A-Z]{4}0[A-Z0-9]{6}$";
    private static final String UPI_RE = "^[a-zA-Z0-9.\\-_]{2,256}@[a-zA-Z]{2,64}$";

    private final PilotPayoutAccountRepository accountRepository;
    private final PilotPayoutRepository payoutRepository;
    private final PilotPayoutJobRepository jobRepository;
    private final PilotRepository pilotRepository;
    private final PilotBonusRepository bonusRepository;
    private final RazorpayXClient razorpayX;
    private final ExpoPushService pushService;
    private final TransactionTemplate tx;

    public PilotPayoutService(PilotPayoutAccountRepository accountRepository,
                              PilotPayoutRepository payoutRepository,
                              PilotPayoutJobRepository jobRepository,
                              PilotRepository pilotRepository,
                              PilotBonusRepository bonusRepository,
                              RazorpayXClient razorpayX,
                              ExpoPushService pushService,
                              PlatformTransactionManager transactionManager) {
        this.accountRepository = accountRepository;
        this.payoutRepository = payoutRepository;
        this.jobRepository = jobRepository;
        this.pilotRepository = pilotRepository;
        this.bonusRepository = bonusRepository;
        this.razorpayX = razorpayX;
        this.pushService = pushService;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public PayoutSummary summary(Long pilotId) {
        PayoutAccountView account = accountRepository.findByPilotId(pilotId).map(PilotPayoutService::toView).orElse(null);
        List<ServiceEnrollment> unpaid = jobRepository.findUnpaid(pilotId, LocalDateTime.now().plusYears(1));
        List<PilotPayout> payouts = payoutRepository.findByPilotIdOrderByCreatedAtDesc(pilotId);
        return new PayoutSummary(
                account,
                sumJobs(unpaid).add(sumBonuses(bonusRepository.findByPilotIdAndPayoutIdIsNullAndEarnedAtBefore(pilotId, LocalDateTime.now().plusYears(1)))),
                unpaid.size(),
                sumPayouts(payouts, PilotPayout.Status.PROCESSING),
                sumPayouts(payouts, PilotPayout.Status.PAID),
                nextRunAt(),
                payouts.stream().limit(30).map(PilotPayoutService::toItem).toList()
        );
    }
    @Transactional
    public PayoutAccountView saveAccount(Long pilotId, PayoutAccountRequest req) {
        if (req == null || req.method() == null) throw new IllegalArgumentException("Choose bank account or UPI");
        Pilot pilot = pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in again"));

        String pan = upper(req.pan());
        if (pan == null || !pan.matches(PAN_RE)) throw new IllegalArgumentException("Enter a valid PAN (eg: ABCDE1234F)");

        String holder = trim(req.accountHolderName());
        String accountNo = null, ifsc = null, upi = null;
        if (req.method() == PilotPayoutAccount.Method.BANK) {
            if (holder == null || holder.length() < 3) throw new IllegalArgumentException("Enter the account holder name as in your bank");
            accountNo = digits(req.accountNumber());
            if (accountNo == null || accountNo.length() < 9 || accountNo.length() > 18) {
                throw new IllegalArgumentException("Enter a valid bank account number");
            }
            if (!accountNo.equals(digits(req.confirmAccountNumber()))) throw new IllegalArgumentException("Account numbers do not match");
            ifsc = upper(req.ifsc());
            if (ifsc == null || !ifsc.matches(IFSC_RE)) throw new IllegalArgumentException("Enter a valid IFSC code (eg: HDFC0001234)");
        } else {
            upi = trim(req.upiId());
            if (upi == null || !upi.matches(UPI_RE)) throw new IllegalArgumentException("Enter a valid UPI ID (eg: name@okaxis)");
            upi = upi.toLowerCase(Locale.ROOT);
            if (holder == null) holder = pilot.getFullName();
        }

        PilotPayoutAccount a = accountRepository.findByPilotId(pilotId)
                .orElseGet(() -> PilotPayoutAccount.builder().pilotId(pilotId).build());

        boolean unchanged = a.getId() != null
                && a.getMethod() == req.method()
                && Objects.equals(a.getAccountNumber(), accountNo)
                && Objects.equals(a.getIfsc(), ifsc)
                && Objects.equals(a.getUpiId(), upi)
                && Objects.equals(a.getPan(), pan)
                && Objects.equals(a.getAccountHolderName(), holder);
        if (unchanged && a.getStatus() != PilotPayoutAccount.Status.REJECTED) return toView(a);

        a.setMethod(req.method());
        a.setAccountHolderName(holder);
        a.setAccountNumber(accountNo);
        a.setIfsc(ifsc);
        a.setUpiId(upi);
        a.setPan(pan);
        a.setStatus(PilotPayoutAccount.Status.PENDING_REVIEW);
        a.setNote(null);
        a.setRzpFundAccountId(null);
        a.setSubmittedAt(LocalDateTime.now());
        a.setVerifiedAt(null);
        return toView(accountRepository.save(a));
    }

    @Transactional(readOnly = true)
    public AdminPayoutAccount adminAccount(Long pilotId) {
        return accountRepository.findByPilotId(pilotId).map(PilotPayoutService::toAdmin).orElse(null);
    }

    @Transactional
    public AdminPayoutAccount adminReview(Long pilotId, PayoutAccountReviewRequest req) {
        if (req == null || (req.status() != PilotPayoutAccount.Status.VERIFIED && req.status() != PilotPayoutAccount.Status.REJECTED)) {
            throw new IllegalArgumentException("status must be VERIFIED or REJECTED");
        }
        PilotPayoutAccount a = accountRepository.findByPilotId(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pilot has not added payout details yet"));
        Pilot pilot = pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pilot not found"));

        if (req.status() == PilotPayoutAccount.Status.REJECTED) {
            if (trim(req.note()) == null) throw new IllegalArgumentException("Tell the pilot what to fix");
            a.setStatus(PilotPayoutAccount.Status.REJECTED);
            a.setNote(trim(req.note()));
            a.setRzpFundAccountId(null);
            a.setVerifiedAt(null);
            accountRepository.save(a);
            toPilot(pilot, "Payout details need attention", "Reason: " + a.getNote(), null);
            return toAdmin(a);
        }

        a.setStatus(PilotPayoutAccount.Status.VERIFIED);
        a.setNote(trim(req.note()));
        a.setVerifiedAt(LocalDateTime.now());
        if (razorpayX.isEnabled()) {
            try {
                link(a, pilot);
            } catch (RuntimeException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Razorpay could not add this account. " + com.vayurathaEcom.vayuecom.exception.FriendlyMessage.of(e, "Please check the bank or UPI details and try again"));
            }
        }
        accountRepository.save(a);
        toPilot(pilot, "Payout account verified ✅", "Your weekly payouts will be sent to " + destination(a) + ".", null);
        return toAdmin(a);
    }

    @Transactional(readOnly = true)
    public AdminPayoutBoard board(PilotPayout.Status status) {
        Map<Long, Object[]> unpaid = new HashMap<>();
        for (Object[] row : jobRepository.unpaidByPilot()) unpaid.put((Long) row[0], row);
        for (Object[] b : bonusRepository.unpaidByPilot()) {
            unpaid.merge((Long) b[0], new Object[]{b[0], b[1], 0L},
                    (jobs, bonus) -> new Object[]{jobs[0], ((BigDecimal) jobs[1]).add((BigDecimal) bonus[1]), jobs[2]});
        }

        List<PilotPayout> payouts = status == null
                ? payoutRepository.findTop200ByOrderByCreatedAtDesc()
                : payoutRepository.findTop200ByStatusOrderByCreatedAtDesc(status);
        List<PilotPayoutAccount> pending = accountRepository.findByStatusOrderBySubmittedAtAsc(PilotPayoutAccount.Status.PENDING_REVIEW);

        Set<Long> pilotIds = new HashSet<>(unpaid.keySet());
        payouts.forEach(p -> pilotIds.add(p.getPilotId()));
        Map<Long, Pilot> pilots = pilotRepository.findAllById(pilotIds).stream()
                .collect(Collectors.toMap(Pilot::getId, Function.identity()));
        Map<Long, PilotPayoutAccount> accounts = accountRepository.findByPilotIdIn(unpaid.keySet()).stream()
                .collect(Collectors.toMap(PilotPayoutAccount::getPilotId, Function.identity()));

        List<AdminDueItem> due = unpaid.values().stream().map(row -> {
                    Long id = (Long) row[0];
                    Pilot p = pilots.get(id);
                    PilotPayoutAccount a = accounts.get(id);
                    PilotPayoutAccount.Status st = a == null ? null : a.getStatus();
                    return new AdminDueItem(id, p == null ? "Pilot #" + id : p.getFullName(), p == null ? null : p.getMobile(),
                            money((BigDecimal) row[1]), ((Number) row[2]).longValue(), st,
                            st == PilotPayoutAccount.Status.VERIFIED);
                })
                .sorted(Comparator.comparing(AdminDueItem::unpaidAmount).reversed())
                .toList();

        List<AdminPayoutItem> items = payouts.stream().map(p -> {
            Pilot pilot = pilots.get(p.getPilotId());
            return new AdminPayoutItem(p.getId(), p.getPilotId(), pilot == null ? "Pilot #" + p.getPilotId() : pilot.getFullName(),
                    pilot == null ? null : pilot.getMobile(), p.getAmount(), p.getJobCount(), p.getStatus(), p.getDestination(),
                    p.getRzpPayoutId(), p.getUtr(), p.getFailureReason(), p.getRunType(), p.getCreatedAt(), p.getPaidAt());
        }).toList();

        return new AdminPayoutBoard(razorpayX.isEnabled(), nextRunAt(), due, items,
                pending.stream().map(PilotPayoutService::toAdmin).toList());
    }

    public PayoutRunResult payNow(Long pilotId) {
        if (!razorpayX.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "RazorpayX is not configured on the server yet");
        }
        return run(LocalDateTime.now(), "MANUAL", pilotId);
    }

    /** Admin "Refresh status" oru payout ku. */
    public void adminSync(Long payoutId) {
        PilotPayout p = payoutRepository.findById(payoutId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payout not found"));
        if (p.getStatus() != PilotPayout.Status.PROCESSING) return;
        syncOne(p);
    }

    // =========================================================
    //  SCHEDULERS
    // =========================================================

    /** Ovvoru Monday 10:00 AM IST. Cutoff = indha Monday 00:00 (so pona vaaram Mon-Sun jobs). */
    @Scheduled(cron = "${pilot.payout.cron:0 0 10 * * MON}", zone = "Asia/Kolkata")
    public void weeklyPayout() {
        if (!razorpayX.isEnabled()) {
            log.info("Weekly pilot payout skipped: RazorpayX not enabled");
            return;
        }
        LocalDateTime cutoff = ZonedDateTime.now(IST)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .toLocalDate().atStartOfDay(IST)
                .withZoneSameInstant(ZoneId.systemDefault())
                .toLocalDateTime();
        PayoutRunResult r = run(cutoff, "WEEKLY", null);
        log.info("Weekly pilot payout: paid={}, skipped={}, failed={}, total=₹{}",
                r.paidPilots(), r.skippedPilots(), r.failedPilots(), r.totalAmount());
    }

    /** RazorpayX la poyitu irukura payouts oda status (processed / reversed) 15 min ku oru thadava check. */
    @Scheduled(fixedDelayString = "PT15M", initialDelayString = "PT2M")
    public void syncProcessing() {
        if (!razorpayX.isEnabled()) return;
        for (PilotPayout p : payoutRepository.findByStatus(PilotPayout.Status.PROCESSING)) {
            try {
                syncOne(p);
            } catch (Exception e) {
                log.warn("Payout {} sync failed: {}", p.getId(), e.getMessage());
            }
        }
    }

    // =========================================================
    //  RUN
    // =========================================================

    private record Created(PilotPayout payout, String skipReason) {}

    private synchronized PayoutRunResult run(LocalDateTime cutoff, String runType, Long onlyPilotId) {
        Set<Long> pilotIds = new LinkedHashSet<>();
        if (onlyPilotId != null) pilotIds.add(onlyPilotId);
        else {
            pilotIds.addAll(jobRepository.findPilotsWithUnpaid(cutoff));
            pilotIds.addAll(bonusRepository.findPilotsWithUnpaid(cutoff));
        }
        int paid = 0, skipped = 0, failed = 0;
        BigDecimal total = BigDecimal.ZERO;
        List<String> messages = new ArrayList<>();

        for (Long pilotId : pilotIds) {
            try {
                Created c = tx.execute(st -> createPayout(pilotId, cutoff, runType));
                if (c == null || c.payout() == null) {
                    skipped++;
                    if (c != null && c.skipReason() != null) messages.add(c.skipReason());
                    continue;
                }
                PilotPayout result = submit(c.payout());
                if (result.getStatus() == PilotPayout.Status.FAILED) {
                    failed++;
                    messages.add("Pilot #" + pilotId + ": " + result.getFailureReason());
                } else {
                    paid++;
                    total = total.add(result.getAmount());
                }
            } catch (Exception e) {
                failed++;
                messages.add("Pilot #" + pilotId + ": " + com.vayurathaEcom.vayuecom.exception.FriendlyMessage.of(e, "payout failed, please try again"));
                log.warn("Payout for pilot {} failed: {}", pilotId, e.getMessage());
            }
        }
        return new PayoutRunResult(paid, skipped, failed, total, messages);
    }

    /** Transaction kulla: payout row + jobs ah adhoda link. Money innum anuppala. */
    private Created createPayout(Long pilotId, LocalDateTime cutoff, String runType) {
        Pilot pilot = pilotRepository.findById(pilotId).orElse(null);
        String name = pilot == null ? "Pilot #" + pilotId : pilot.getFullName();
        PilotPayoutAccount a = accountRepository.findByPilotId(pilotId).orElse(null);
        if (a == null) return new Created(null, name + ": no payout account added");
        if (a.getStatus() != PilotPayoutAccount.Status.VERIFIED) return new Created(null, name + ": payout account not verified");
        if (a.getRzpFundAccountId() == null) {
            try {
                link(a, pilot);
                accountRepository.save(a);
            } catch (RuntimeException e) {
                return new Created(null, name + ": could not link account to Razorpay. " + com.vayurathaEcom.vayuecom.exception.FriendlyMessage.of(e, "Please check the bank or UPI details"));
            }
        }

        List<ServiceEnrollment> jobs = jobRepository.findUnpaid(pilotId, cutoff);
        List<PilotBonus> bonuses = bonusRepository.findByPilotIdAndPayoutIdIsNullAndEarnedAtBefore(pilotId, cutoff);
        BigDecimal amount = sumJobs(jobs).add(sumBonuses(bonuses));
        if (amount.compareTo(MIN_PAYOUT) < 0) return new Created(null, null);

        PilotPayout payout = payoutRepository.save(PilotPayout.builder()
                .pilotId(pilotId)
                .amount(amount)
                .jobCount(jobs.size())
                .status(PilotPayout.Status.PROCESSING)
                .method(a.getMethod())
                .destination(destination(a))
                .rzpFundAccountId(a.getRzpFundAccountId())
                .runType(runType)
                .updatedAt(LocalDateTime.now())
                .build());
        jobs.forEach(j -> j.setPilotPayoutId(payout.getId()));
        jobRepository.saveAll(jobs);
        bonuses.forEach(b -> b.setPayoutId(payout.getId()));
        bonusRepository.saveAll(bonuses);
        return new Created(payout, null);
    }

    private PilotPayout submit(PilotPayout p) {
        try {
            JsonNode res = razorpayX.createPayout(p.getRzpFundAccountId(), paise(p.getAmount()), p.getMethod(),
                    "PP" + p.getId(), "vayuratha-pilot-payout-" + p.getId());
            return tx.execute(st -> apply(p.getId(), res));
        } catch (RazorpayXClient.RejectedException e) {
            return tx.execute(st -> close(p.getId(), PilotPayout.Status.FAILED, e.getMessage()));
        } catch (RazorpayXClient.UnknownResultException e) {

            log.warn("Payout {} result unknown, will retry: {}", p.getId(), e.getMessage());
            return p;
        }
    }

    private void syncOne(PilotPayout p) {
        if (p.getRzpPayoutId() == null) {
            if (p.getCreatedAt() != null && p.getCreatedAt().isAfter(LocalDateTime.now().minusMinutes(5))) return;
            submit(p);
            return;
        }
        JsonNode res = razorpayX.fetchPayout(p.getRzpPayoutId());
        tx.executeWithoutResult(st -> apply(p.getId(), res));
    }

    private PilotPayout apply(Long payoutId, JsonNode res) {
        PilotPayout p = payoutRepository.findById(payoutId).orElseThrow();
        if (p.getStatus() != PilotPayout.Status.PROCESSING) return p;
        p.setRzpPayoutId(res.path("id").asText(p.getRzpPayoutId()));
        String status = res.path("status").asText("processing");
        String reason = emptyToNull(res.path("status_details").path("description").asText(null));
        switch (status) {
            case "processed" -> {
                p.setStatus(PilotPayout.Status.PAID);
                p.setUtr(emptyToNull(res.path("utr").asText(null)));
                p.setPaidAt(LocalDateTime.now());
                p.setUpdatedAt(LocalDateTime.now());
                payoutRepository.save(p);
                pilotRepository.findById(p.getPilotId()).ifPresent(pilot -> toPilot(pilot, "Payout sent 💸",
                        inr(p.getAmount()) + (p.getJobCount() == 0 ? "" : " for " + p.getJobCount() + " job" + (p.getJobCount() == 1 ? "" : "s"))
                                + " has been sent to " + p.getDestination() + ".", p.getId()));
                return p;
            }
            case "reversed" -> {
                return close(p.getId(), PilotPayout.Status.REVERSED, reason == null ? "Payout was reversed by the bank" : reason);
            }
            case "failed", "rejected", "cancelled" -> {
                return close(p.getId(), PilotPayout.Status.FAILED, reason == null ? "Payout " + status : reason);
            }
            default -> {
                p.setUpdatedAt(LocalDateTime.now());
                return payoutRepository.save(p);
            }
        }
    }

    private PilotPayout close(Long payoutId, PilotPayout.Status status, String reason) {
        PilotPayout p = payoutRepository.findById(payoutId).orElseThrow();
        p.setStatus(status);
        p.setFailureReason(reason);
        p.setUpdatedAt(LocalDateTime.now());
        payoutRepository.save(p);
        jobRepository.release(p.getId());
        bonusRepository.release(p.getId());
        pilotRepository.findById(p.getPilotId()).ifPresent(pilot -> toPilot(pilot, "Payout could not be sent",
                inr(p.getAmount()) + " could not be sent to " + p.getDestination()
                        + ". Please check your payout details. We will retry in the next payout.", p.getId()));
        return p;
    }

    private void link(PilotPayoutAccount a, Pilot pilot) {
        if (pilot == null) throw new IllegalStateException("Pilot not found");
        if (a.getRzpContactId() == null) a.setRzpContactId(razorpayX.createContact(pilot));
        a.setRzpFundAccountId(razorpayX.createFundAccount(a.getRzpContactId(), a));
    }

    private static LocalDateTime nextRunAt() {
        ZonedDateTime now = ZonedDateTime.now(IST);
        ZonedDateTime run = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).withHour(10).withMinute(0).withSecond(0).withNano(0);
        if (!run.isAfter(now)) run = run.plusWeeks(1);
        return run.toLocalDateTime();
    }

    private void toPilot(Pilot p, String title, String body, Long payoutId) {
        try {
            if (p.getPushToken() == null || p.getPushToken().isBlank()) return;
            Map<String, Object> data = new HashMap<>();
            data.put("type", "PAYOUT");
            if (payoutId != null) data.put("payoutId", payoutId);
            pushService.sendPushNotification(p.getPushToken(), title, body, data);
        } catch (Exception e) {
            log.warn("Payout push failed for pilot {}: {}", p.getId(), e.getMessage());
        }
    }

    private static PayoutAccountView toView(PilotPayoutAccount a) {
        return new PayoutAccountView(a.getMethod(), a.getAccountHolderName(), mask(a.getAccountNumber()), a.getIfsc(),
                a.getUpiId(), maskPan(a.getPan()), a.getStatus(), a.getNote(), a.getSubmittedAt(), a.getVerifiedAt());
    }

    private static AdminPayoutAccount toAdmin(PilotPayoutAccount a) {
        return new AdminPayoutAccount(a.getPilotId(), a.getMethod(), a.getAccountHolderName(), a.getAccountNumber(),
                a.getIfsc(), a.getUpiId(), a.getPan(), a.getStatus(), a.getNote(), a.getRzpFundAccountId() != null,
                a.getSubmittedAt(), a.getVerifiedAt());
    }

    private static PayoutItem toItem(PilotPayout p) {
        return new PayoutItem(p.getId(), p.getAmount(), p.getJobCount(), p.getStatus(), p.getDestination(), p.getUtr(),
                p.getFailureReason(), p.getCreatedAt(), p.getPaidAt());
    }

    private static String destination(PilotPayoutAccount a) {
        if (a.getMethod() == PilotPayoutAccount.Method.UPI) return a.getUpiId();
        String bank = a.getIfsc() == null ? "Bank" : a.getIfsc().substring(0, 4);
        return bank + " " + mask(a.getAccountNumber());
    }

    private static String mask(String number) {
        if (number == null || number.length() < 4) return number;
        return "••••" + number.substring(number.length() - 4);
    }

    private static String maskPan(String pan) {
        if (pan == null || pan.length() < 4) return pan;
        return "XXXXXX" + pan.substring(pan.length() - 4);
    }

    private static BigDecimal sumJobs(List<ServiceEnrollment> jobs) {
        return money(jobs.stream().map(ServiceEnrollment::getPilotPayout).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static BigDecimal sumBonuses(List<PilotBonus> bonuses) {
        return money(bonuses.stream().map(PilotBonus::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static BigDecimal sumPayouts(List<PilotPayout> list, PilotPayout.Status status) {
        return money(list.stream().filter(p -> p.getStatus() == status).map(PilotPayout::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static BigDecimal money(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
    }

    private static long paise(BigDecimal amount) {
        return amount.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static String inr(BigDecimal v) {
        return "₹" + String.format(Locale.ENGLISH, "%,.0f", v);
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String upper(String s) {
        String t = trim(s);
        return t == null ? null : t.toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private static String digits(String s) {
        if (s == null) return null;
        String d = s.replaceAll("\\s+", "");
        return d.isEmpty() || !d.matches("\\d+") ? null : d;
    }

    private static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}