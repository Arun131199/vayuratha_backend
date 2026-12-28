package com.vayurathaEcom.vayuecom.service.activity;

import com.vayurathaEcom.vayuecom.enitity.ActivityLog;
import com.vayurathaEcom.vayuecom.repository.ActivityLogRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityLogService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    public record StaffOption(Long id, String name) {}

    public record ActivityItem(Long id, java.time.Instant at, String staffName, String module, String action, String target, String details) {}

    public record ActivityPage(List<ActivityItem> items, long total, int pages, List<String> modules, List<StaffOption> staff) {}

    private final ActivityLogRepository logs;

    @Value("${activity-log.keep-days:365}")
    private int keepDays;

    /** from and to are Indian days, both included. */
    @Transactional(readOnly = true)
    public ActivityPage find(Long staffId, String module, String search, LocalDate from, LocalDate to, int page, int size) {
        Page<ActivityLog> found = logs.findAll((root, q, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (staffId != null) all.add(cb.equal(root.get("staffId"), staffId));
            if (module != null && !module.isBlank()) all.add(cb.equal(root.get("module"), module));
            if (from != null) all.add(cb.greaterThanOrEqualTo(root.get("createdAt"), serverTime(from)));
            if (to != null) all.add(cb.lessThan(root.get("createdAt"), serverTime(to.plusDays(1))));
            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                all.add(cb.or(cb.like(cb.lower(root.get("target")), like, '\\'), cb.like(cb.lower(root.get("details")), like, '\\')));
            }
            return cb.and(all.toArray(Predicate[]::new));
        }, PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(Sort.Direction.DESC, "id")));
        return new ActivityPage(found.stream().map(a -> new ActivityItem(a.getId(), a.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant(),
                a.getStaffName(), a.getModule(), a.getAction(), a.getTarget(), a.getDetails())).toList(),
                found.getTotalElements(), found.getTotalPages(), logs.findModules(),
                logs.findStaff().stream().map(s -> new StaffOption((Long) s[0], (String) s[1])).toList());
    }

    @Transactional
    @Scheduled(cron = "0 40 2 * * *", zone = "Asia/Kolkata")
    public void removeOld() {
        int gone = logs.deleteOlderThan(LocalDateTime.now().minusDays(keepDays));
        if (gone > 0) log.info("Activity log: {} old lines removed", gone);
    }

    private static LocalDateTime serverTime(LocalDate istDay) {
        return istDay.atStartOfDay(IST).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }
}
