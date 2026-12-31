package com.vayurathaEcom.vayuecom.service.notification;

import com.vayurathaEcom.vayuecom.DTO.notification.NotificationAutomationDtos.AutoRunResult;
import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.AudienceUser;
import com.vayurathaEcom.vayuecom.enitity.NotificationLog;
import com.vayurathaEcom.vayuecom.enitity.NotificationRule;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.NotificationSegment;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationLogRepository;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationRuleRepository;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationUserRepository;
import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import jakarta.annotation.PreDestroy;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationAutomationService {

    public static final String AUTO_SENDER = "AUTO";
    private static final long LOCK_KEY = 7_204_001L;
    private static final int HISTORY_DAYS = 95;

    private final NotificationRuleRepository rules;
    private final NotificationAudienceService audienceService;
    private final NotificationUserRepository users;
    private final NotificationLogRepository logs;
    private final ExpoPushService expoPushService;

    @Value("${notifications.auto.window-start-hour:9}")
    private int windowStartHour;

    @Value("${notifications.auto.window-end-hour:21}")
    private int windowEndHour;

    @Value("${notifications.auto.zone:Asia/Kolkata}")
    private String zone;

    @Value("${notifications.auto.max-per-user-per-day:2}")
    private int maxPerUserPerDay;

    @PersistenceContext
    private EntityManager em;

    private final ExecutorService executor = Executors.newFixedThreadPool(4);

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }

    @Value("${notifications.auto.scheduler-enabled:false}")
    private String schedulerEnabled;

    /** Whether this server sends by itself. When off, enabled rules only go out with "Run now". */
    public boolean schedulerOn() {
        return "true".equalsIgnoreCase(schedulerEnabled);
    }

    @Transactional
    public AutoRunResult runCycle(boolean ignoreWindow, boolean dryRun) {
        if (!dryRun && !tryAcquireLock()) {
            return new AutoRunResult(false, "Another instance is already running this cycle", 0, Map.of());
        }
        if (!ignoreWindow && !insideSendWindow()) {
            return new AutoRunResult(false,
                    "Outside the send window (" + windowStartHour + ":00 - " + windowEndHour + ":00 " + zone + ")",
                    0, Map.of());
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfToday = ZonedDateTime.now(ZoneId.of(zone))
                .toLocalDate().atStartOfDay(ZoneId.of(zone))
                .withZoneSameInstant(ZoneId.systemDefault())
                .toLocalDateTime();

        Map<String, Integer> perSegment = new LinkedHashMap<>();
        Map<Long, Integer> sentThisRun = new HashMap<>();
        List<Runnable> jobs = new ArrayList<>();
        int total = 0;

        for (NotificationRule rule : rules.findByEnabledTrue()) {
            NotificationSegment segment = NotificationSegment.from(rule.getSegment());
            LocalDateTime oldestAllowed = now.minusHours(rule.getMaxAgeHours());

            // since == null means we cannot tell how old it is - skip to be safe
            List<AudienceUser> candidates = audienceService.audience(segment, rule.getDelayHours()).stream()
                    .filter(AudienceUser::hasPushToken)
                    .filter(a -> a.since() != null && !a.since().isBefore(oldestAllowed))
                    .toList();

            if (candidates.isEmpty()) {
                perSegment.put(segment.name(), 0);
                continue;
            }

            List<Long> ids = candidates.stream().map(AudienceUser::userId).toList();
            Map<Long, User> userMap = users.findActiveByIds(ids).stream()
                    .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));

            Map<Long, List<LocalDateTime>> history = new HashMap<>();
            for (Object[] row : logs.recent(segment.name(), ids, now.minusDays(HISTORY_DAYS))) {
                history.computeIfAbsent((Long) row[0], k -> new ArrayList<>()).add((LocalDateTime) row[1]);
            }

            Map<Long, Long> todayCounts = new HashMap<>();
            for (Object[] row : logs.countBySender(ids, AUTO_SENDER, startOfToday)) {
                todayCounts.put((Long) row[0], (Long) row[1]);
            }

            Map<String, Object> data = Map.of(
                    "type", "ENGAGEMENT",
                    "segment", segment.name(),
                    "target", segment.getTarget(),
                    "auto", true);

            int queuedForSegment = 0;
            for (AudienceUser candidate : candidates) {
                Long userId = candidate.userId();
                User user = userMap.get(userId);
                if (user == null) {
                    continue;
                }

                List<LocalDateTime> past = history.getOrDefault(userId, List.of());
                LocalDateTime episodeStart = candidate.since();

                long inThisEpisode = past.stream().filter(t -> !t.isBefore(episodeStart)).count();
                if (inThisEpisode >= rule.getMaxReminders()) {
                    continue;
                }

                LocalDateTime repeatCutoff = now.minusHours(rule.getRepeatHours());
                if (past.stream().anyMatch(t -> t.isAfter(repeatCutoff))) {
                    continue;
                }

                int sentToday = todayCounts.getOrDefault(userId, 0L).intValue() + sentThisRun.getOrDefault(userId, 0);
                if (sentToday >= maxPerUserPerDay) {
                    continue;
                }

                queuedForSegment++;
                if (dryRun) {
                    continue;
                }

                String firstName = firstName(user.getName());
                String title = candidate.fill(rule.getTitle(), firstName);
                String body = candidate.fill(rule.getBody(), firstName);
                String token = user.getPushToken();

                NotificationLog entry = new NotificationLog();
                entry.setUserId(userId);
                entry.setSegment(segment.name());
                entry.setTitle(truncate(title, 200));
                entry.setBody(truncate(body, 1000));
                entry.setTarget(segment.getTarget());
                entry.setSentBy(AUTO_SENDER);
                logs.save(entry);

                sentThisRun.merge(userId, 1, Integer::sum);
                jobs.add(() -> expoPushService.sendPushNotification(token, title, body, data));
            }

            perSegment.put(segment.name(), queuedForSegment);
            total += queuedForSegment;
        }

        if (!dryRun) {
            dispatchAfterCommit(jobs);
        }
        log.info("Notification cycle done: dryRun={}, total={}, perSegment={}", dryRun, total, perSegment);

        return new AutoRunResult(true, dryRun ? "Preview only - nothing was sent" : "Notifications queued", total, perSegment);
    }

    private boolean tryAcquireLock() {
        Object result = em.createNativeQuery("select pg_try_advisory_xact_lock(:key)")
                .setParameter("key", LOCK_KEY)
                .getSingleResult();
        return Boolean.TRUE.equals(result);
    }

    private boolean insideSendWindow() {
        int hour = ZonedDateTime.now(ZoneId.of(zone)).getHour();
        return hour >= windowStartHour && hour < windowEndHour;
    }

    private void dispatchAfterCommit(List<Runnable> jobs) {
        if (jobs.isEmpty()) {
            return;
        }
        Runnable dispatch = () -> jobs.forEach(executor::submit);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            dispatch.run();
        }
    }

    private String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "there";
        }
        return fullName.trim().split("\\s+")[0];
    }

    private String truncate(String value, int max) {
        return value.length() > max ? value.substring(0, max) : value;
    }
}