package com.vayurathaEcom.vayuecom.service.meta;

import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.LeadAssignment;
import com.vayurathaEcom.vayuecom.enitity.meta.*;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.LeadAssignmentRepository;
import com.vayurathaEcom.vayuecom.repository.meta.*;
import com.vayurathaEcom.vayuecom.service.EmailService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

/**
 * Gives every new lead to the next sales member in turn. The same phone number goes to the member who had it before.
 * A lead that staff already assigned, and leads from before it was switched on, are left alone.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LeadShareService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final LocalTime OPEN = LocalTime.of(9, 30), CLOSE = LocalTime.of(18, 30);

    /** Where a kind of lead lives. ownTable: the lead itself remembers its member, instead of lead_assignments. */
    private record Source(String entity, String name, String mobile, String created, String label, String ownTable) {}

    private static final Map<LeadType, Source> SOURCES = new EnumMap<>(Map.of(
            LeadType.META, new Source("MetaLead", "fullName", "mobile", "receivedAt", "Meta lead", null),
            LeadType.RPC, new Source("RpcEnroll", "username", "mobile", "createdAt", "RPC enquiry", "assignedTo.id"),
            LeadType.COURSE, new Source("CourseEnrollment", "fullName", "mobile", "enrolledAt", "Course enrollment", null),
            LeadType.SERVICE, new Source("ServiceEnrollment", "fullName", "mobileNumber", "createdAt", "Service booking", null),
            LeadType.BUSINESS, new Source("BusinessEnquiry", "contactName", "contactMobile", "createdAt", "Business enquiry", "assignedToUserId"),
            LeadType.REPAIR, new Source("DroneRepairRequest", "customerName", "customerMobile", "createdAt", "Repair request", "assignedToUserId")));

    private final EntityManager em;
    private final PlatformTransactionManager transactions;
    private final CompanyUserRepository staff;
    private final LeadAssignmentRepository assignments;
    private final LeadShareMemberRepository members;
    private final LeadShareRuleRepository rules;
    private final MetaConfigRepository configs;
    private final MetaLeadRepository metaLeads;
    private final EmailService mail;

    public record Member(Long staffId, String name, String role, boolean chosen, boolean paused, long openLeads) {}

    public record Settings(boolean on, int remindHours, List<Member> members, List<LeadType> types, List<LeadType> allTypes) {}

    public Settings settings() {
        MetaConfig c = configs.findById(MetaSyncService.ID).orElseGet(MetaConfig::new);
        Map<Long, LeadShareMember> chosen = new HashMap<>();
        members.findAll().forEach(m -> chosen.put(m.getStaffId(), m));
        Map<Long, Long> open = new HashMap<>();
        em.createQuery("select a.assignedTo.id, count(a) from LeadAssignment a, MetaLead l where a.leadType = :t and l.id = a.entityId and l.status in (NEW, CONTACTED, INTERESTED) group by a.assignedTo.id", Object[].class)
                .setParameter("t", LeadType.META).getResultList().forEach(r -> open.put((Long) r[0], (Long) r[1]));
        List<Member> list = staff.findAllActiveOrdered().stream().filter(u -> !Boolean.TRUE.equals(u.getArchived()))
                .map(u -> new Member(u.getId(), u.getName(), u.getRole() == null ? null : u.getRole().getName(), chosen.containsKey(u.getId()),
                        chosen.containsKey(u.getId()) && chosen.get(u.getId()).isPaused(), open.getOrDefault(u.getId(), 0L))).toList();
        return new Settings(Boolean.TRUE.equals(c.getShareOn()), c.getRemindHours() == null ? 0 : c.getRemindHours(), list,
                rules.findAll().stream().map(LeadShareRule::getType).sorted().toList(), List.copyOf(SOURCES.keySet()));
    }

    /** chosen: staff id to paused or not. */
    public synchronized void save(boolean on, int remindHours, Map<Long, Boolean> chosen, Set<LeadType> types) {
        if (!SOURCES.keySet().containsAll(types)) throw bad("This kind of lead can't be shared automatically");
        if (remindHours < 0 || remindHours > 72) throw bad("Choose a reminder time between 0 and 72 hours");
        if (on && (chosen.isEmpty() || types.isEmpty())) throw bad("Tick at least one member and one kind of lead");
        new TransactionTemplate(transactions).executeWithoutResult(tx -> {
            MetaConfig c = configs.findById(MetaSyncService.ID).orElseGet(() -> MetaConfig.builder().id(MetaSyncService.ID).build());
            boolean justOn = on && !Boolean.TRUE.equals(c.getShareOn());
            c.setShareOn(on);
            c.setRemindHours(remindHours);
            configs.save(c);
            members.findAll().stream().filter(m -> !chosen.containsKey(m.getStaffId())).forEach(members::delete);
            chosen.forEach((id, paused) -> {
                if (!staff.existsById(id)) throw bad("Staff member not found");
                LeadShareMember m = members.findById(id).orElseGet(() -> LeadShareMember.builder().staffId(id).build());
                m.setPaused(Boolean.TRUE.equals(paused));
                members.save(m);
            });
            rules.findAll().stream().filter(r -> !types.contains(r.getType())).forEach(rules::delete);
            for (LeadType t : types) {
                LeadShareRule r = rules.findById(t).orElse(null);
                if (r == null || justOn) rules.save(new LeadShareRule(t, LocalDateTime.now()));
            }
        });
    }

    @Scheduled(initialDelay = 90_000, fixedDelay = 60_000)
    void everyMinute() {
        try {
            sweep();
            remind(LocalDateTime.now(IST));
        } catch (Exception e) {
            log.error("Leads could not be shared", e);
        }
    }

    /** Assigns every lead that waits. With nobody available they stay unassigned until someone is. */
    public synchronized int sweep() {
        if (!Boolean.TRUE.equals(configs.findById(MetaSyncService.ID).map(MetaConfig::getShareOn).orElse(false))) return 0;
        int done = 0;
        for (LeadShareRule rule : rules.findAll()) {
            Source s = SOURCES.get(rule.getType());
            for (Object[] lead : waiting(rule, s)) {
                CompanyUser to = next((String) lead[2]);
                if (to == null) return done;
                Long id = ((Number) lead[0]).longValue();
                if (!Boolean.TRUE.equals(new TransactionTemplate(transactions).execute(tx -> assign(rule.getType(), s, id, to)))) continue;
                done++;
                tell(to, "New lead: " + lead[1], "A new " + s.label().toLowerCase() + " is assigned to you.\n\n  Name  : " + lead[1] + "\n  Phone : " + Objects.toString(lead[2], "-")
                        + "\n\nPlease contact them soon. The details are in the dashboard.");
            }
        }
        return done;
    }

    private List<Object[]> waiting(LeadShareRule rule, Source s) {
        String free = s.ownTable() != null ? "e." + s.ownTable().replace(".id", "") + " is null"
                : "not exists (select 1 from LeadAssignment a where a.leadType = :t and a.entityId = e.id)";
        return em.createQuery("select e.id, e." + s.name() + ", e." + s.mobile() + " from " + s.entity() + " e where e." + s.created() + " >= :since and " + free
                        + (rule.getType() == LeadType.META ? " and e.fullName <> '[deleted]'" : "")
                        + " and not exists (select 1 from ArchivedRecord r where r.leadType = :t and r.entityId = e.id) order by e." + s.created() + ", e.id", Object[].class)
                .setParameter("since", rule.getSince()).setParameter("t", rule.getType()).setMaxResults(100).getResultList();
    }

    private CompanyUser next(String mobile) {
        Map<Long, CompanyUser> ready = new LinkedHashMap<>();
        members.findAll().stream().filter(m -> !m.isPaused())
                .sorted(Comparator.comparing(LeadShareMember::getLastAssignedAt, Comparator.nullsFirst(Comparator.naturalOrder())).thenComparing(LeadShareMember::getStaffId))
                .forEach(m -> staff.findById(m.getStaffId()).filter(u -> !Boolean.FALSE.equals(u.getActive()) && !Boolean.TRUE.equals(u.getArchived()))
                        .ifPresent(u -> ready.put(u.getId(), u)));
        if (ready.isEmpty()) return null;
        Long before = earlier(mobile);
        return before != null && ready.containsKey(before) ? ready.get(before) : ready.values().iterator().next();
    }

    /** Who had this phone number before, in any kind of lead. */
    private Long earlier(String mobile) {
        String number = mobile == null ? "" : mobile.replaceAll("\\D", "");
        if (number.length() < 10) return null;
        String like = "%" + number.substring(number.length() - 10);
        for (Map.Entry<LeadType, Source> e : SOURCES.entrySet()) {
            Source s = e.getValue();
            var query = s.ownTable() != null
                    ? em.createQuery("select e." + s.ownTable() + " from " + s.entity() + " e where e." + s.ownTable() + " is not null and e." + s.mobile() + " like :m order by e.id desc", Long.class)
                    : em.createQuery("select a.assignedTo.id from LeadAssignment a, " + s.entity() + " e where a.leadType = :t and a.entityId = e.id and e." + s.mobile() + " like :m order by a.assignedAt desc", Long.class)
                    .setParameter("t", e.getKey());
            List<Long> found = query.setParameter("m", like).setMaxResults(1).getResultList();
            if (!found.isEmpty()) return found.getFirst();
        }
        return null;
    }

    private boolean assign(LeadType type, Source s, Long id, CompanyUser to) {
        LocalDateTime now = LocalDateTime.now();
        if (s.ownTable() == null) {
            if (assignments.findByLeadTypeAndEntityId(type, id).isPresent()) return false;
            assignments.save(LeadAssignment.builder().leadType(type).entityId(id).assignedTo(to).assignedAt(now).build());
        } else {
            // "is null" again: staff may have assigned it a moment ago
            var update = type == LeadType.RPC
                    ? em.createQuery("update RpcEnroll e set e.assignedTo = :u, e.assignedAt = :now where e.id = :id and e.assignedTo is null").setParameter("u", to)
                    : em.createQuery("update " + s.entity() + " e set e.assignedToUserId = :u, e.assignedToName = :name, e.assignedToEmail = :email, e.assignedAt = :now where e.id = :id and e.assignedToUserId is null")
                    .setParameter("u", to.getId()).setParameter("name", to.getName()).setParameter("email", to.getEmail());
            if (update.setParameter("now", now).setParameter("id", id).executeUpdate() == 0) return false;
        }
        members.findById(to.getId()).ifPresent(m -> {
            m.setLastAssignedAt(now);
            members.save(m);
        });
        return true;
    }

    /** One mail for a Meta lead that is still New, without a remark, after the chosen office hours. */
    void remind(LocalDateTime now) {
        MetaConfig c = configs.findById(MetaSyncService.ID).orElse(null);
        if (c == null || !Boolean.TRUE.equals(c.getShareOn()) || c.getRemindHours() == null || c.getRemindHours() == 0 || officeMinutes(now.minusMinutes(1), now) == 0) return;
        List<Object[]> late = em.createQuery("""
                select l.id, l.fullName, l.mobile, a.assignedTo.id, a.assignedAt from MetaLead l, LeadAssignment a
                where a.leadType = :t and a.entityId = l.id and l.status = NEW and l.remindedAt is null
                and not exists (select 1 from LeadRemark r where r.leadType = :t and r.entityId = l.id)""", Object[].class)
                .setParameter("t", LeadType.META).setMaxResults(200).getResultList();
        for (Object[] l : late) {
            LocalDateTime since = ((LocalDateTime) l[4]).atZone(ZoneId.systemDefault()).withZoneSameInstant(IST).toLocalDateTime();
            if (officeMinutes(since, now) < c.getRemindHours() * 60L) continue;
            new TransactionTemplate(transactions).executeWithoutResult(tx -> metaLeads.findById((Long) l[0]).ifPresent(x -> {
                x.setRemindedAt(LocalDateTime.now());
                metaLeads.save(x);
            }));
            staff.findById((Long) l[3]).ifPresent(u -> tell(u, "Reminder: please contact " + l[1], "This Meta lead is still waiting for a call.\n\n  Name  : " + l[1] + "\n  Phone : " + Objects.toString(l[2], "-")));
        }
    }

    /** Minutes between two Indian times, counting only Monday to Saturday, 9:30 AM to 6:30 PM. */
    static long officeMinutes(LocalDateTime from, LocalDateTime to) {
        long minutes = 0;
        for (LocalDate d = from.toLocalDate(); !d.isAfter(to.toLocalDate()) && minutes < 72 * 60; d = d.plusDays(1)) {
            if (d.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
            LocalDateTime start = d.atTime(OPEN), end = d.atTime(CLOSE);
            if (from.isAfter(start)) start = from;
            if (to.isBefore(end)) end = to;
            if (end.isAfter(start)) minutes += Duration.between(start, end).toMinutes();
        }
        return minutes;
    }

    private void tell(CompanyUser to, String subject, String body) {
        try {
            mail.sendEmail(to.getEmail(), subject, "Hi " + to.getName() + ",\n\n" + body + "\n\nTeam Vayuratha");
        } catch (Exception e) {
            log.warn("Lead mail to staff {} was not sent: {}", to.getId(), e.getMessage());
        }
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
