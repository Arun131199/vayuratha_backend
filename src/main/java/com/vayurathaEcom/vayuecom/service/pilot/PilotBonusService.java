package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotBonus;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotBonusRule;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotBonusRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotBonusRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Weekly bonus: finish enough jobs from Monday to Sunday (Indian time) and get extra money with the weekly payout. */
@Service
@RequiredArgsConstructor
public class PilotBonusService {

    static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final int MAX_JOBS = 200;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("50000");

    private final PilotBonusRuleRepository ruleRepository;
    private final PilotBonusRepository bonusRepository;

    /** Call in the transaction that completes the job, with the pilot row locked. */
    void afterCompletion(Long pilotId, LocalDateTime completedAt) {
        List<PilotBonusRule> rules = ruleRepository.findAllByOrderByJobs();
        if (rules.isEmpty()) return;
        LocalDate week = weekOf(completedAt);
        long done = jobsIn(pilotId, week);
        for (PilotBonusRule rule : rules) {
            if (done < rule.getJobs() || bonusRepository.existsByPilotIdAndWeekStartAndJobs(pilotId, week, rule.getJobs())) continue;
            bonusRepository.save(PilotBonus.builder().pilotId(pilotId).weekStart(week).jobs(rule.getJobs())
                    .amount(rule.getAmount()).earnedAt(completedAt).build());
        }
    }

    @Transactional(readOnly = true)
    public BonusView view(Long pilotId) {
        LocalDate week = weekOf(LocalDateTime.now());
        List<PilotBonus> all = bonusRepository.findByPilotIdOrderByEarnedAtDesc(pilotId);
        Set<Integer> earned = all.stream().filter(b -> b.getWeekStart().equals(week)).map(PilotBonus::getJobs).collect(Collectors.toSet());
        return new BonusView((int) jobsIn(pilotId, week), week.plusDays(6),
                ruleRepository.findAllByOrderByJobs().stream()
                        .map(r -> new BonusTarget(r.getJobs(), r.getAmount(), earned.contains(r.getJobs()))).toList(),
                all.stream().limit(20).map(b -> new BonusItem(b.getWeekStart(), b.getJobs(), b.getAmount(), b.getEarnedAt())).toList());
    }

    @Transactional(readOnly = true)
    public List<BonusRule> rules() {
        return ruleRepository.findAllByOrderByJobs().stream().map(r -> new BonusRule(r.getId(), r.getJobs(), r.getAmount())).toList();
    }

    /** A target that exists already gets the new amount. Bonuses already earned do not change. */
    @Transactional
    public List<BonusRule> saveRule(BonusRule req) {
        if (req.jobs() == null || req.jobs() < 1 || req.jobs() > MAX_JOBS) throw bad("Jobs must be between 1 and " + MAX_JOBS);
        if (req.amount() == null || req.amount().compareTo(BigDecimal.ONE) < 0 || req.amount().compareTo(MAX_AMOUNT) > 0
                || req.amount().stripTrailingZeros().scale() > 2) {
            throw bad("The bonus must be between ₹1 and ₹" + MAX_AMOUNT.toPlainString());
        }
        PilotBonusRule rule = ruleRepository.findByJobs(req.jobs()).orElseGet(PilotBonusRule::new);
        rule.setJobs(req.jobs());
        rule.setAmount(req.amount());
        ruleRepository.saveAndFlush(rule);
        return rules();
    }

    @Transactional
    public List<BonusRule> deleteRule(Long id) {
        ruleRepository.findById(id).ifPresent(ruleRepository::delete);
        ruleRepository.flush();
        return rules();
    }

    private long jobsIn(Long pilotId, LocalDate week) {
        return bonusRepository.countJobs(pilotId, serverTime(week), serverTime(week.plusWeeks(1)));
    }

    /** Times are saved in the server's zone; weeks and months follow Indian time. */
    static LocalDateTime serverTime(LocalDate istDay) {
        return istDay.atStartOfDay(IST).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    static LocalDateTime indianTime(LocalDateTime serverTime) {
        return serverTime.atZone(ZoneId.systemDefault()).withZoneSameInstant(IST).toLocalDateTime();
    }

    private static LocalDate weekOf(LocalDateTime serverTime) {
        return indianTime(serverTime).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
