package com.vayurathaEcom.vayuecom.service.meta;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.LeadAssignment;
import com.vayurathaEcom.vayuecom.enitity.meta.MetaLead;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import com.vayurathaEcom.vayuecom.enums.meta.MetaLeadStatus;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.meta.MetaLeadRepository;
import com.vayurathaEcom.vayuecom.security.AccessGuard;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Dashboard > Meta Leads. Staff see the leads assigned to them; admins and "All Leads" see every lead. */
@Service
@RequiredArgsConstructor
public class MetaLeadService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final int EXPORT_MAX = 20000;

    private final MetaLeadRepository leads;
    private final MetaSyncService sync;
    private final CompanyUserRepository staff;
    private final AccessGuard guard;
    private final EntityManager em;
    private final ObjectMapper json = new ObjectMapper();

    public record Item(Long id, String name, String mobile, String email, String city, String formName, String adId, String adName, String campaignName,
                       Map<String, Object> answers, Instant receivedAt, MetaLeadStatus status, Long assignedToId, String assignedTo) {}

    public record Ad(String id, String name) {}

    /** seesAll: may assign leads and open the ad-wise list. */
    public record Page(List<Item> items, long total, int pages, long today, long month, long waiting, long converted, List<Ad> ads, boolean seesAll) {}

    public record AdRow(String adId, String adName, String campaignName, BigDecimal spent, long leads, BigDecimal costPerLead, long contacted, long converted) {}

    /** spendProblem: why the amounts are missing, or null. */
    public record AdReport(List<AdRow> rows, String spendProblem) {}

    public record Filter(String search, String adId, MetaLeadStatus status, LocalDate from, LocalDate to) {}

    @Transactional(readOnly = true)
    public Page find(Filter f, int page, int size) {
        org.springframework.data.domain.Page<MetaLead> found = leads.findAll(match(f), PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100), NEWEST));
        LocalDate today = LocalDate.now(IST);
        Filter all = new Filter(null, null, null, null, null);
        return new Page(items(found.getContent()), found.getTotalElements(), found.getTotalPages(),
                leads.count(match(new Filter(null, null, null, today, today))),
                leads.count(match(new Filter(null, null, null, today.withDayOfMonth(1), today))),
                leads.count(match(new Filter(null, null, MetaLeadStatus.NEW, null, null))),
                leads.count(match(new Filter(null, null, MetaLeadStatus.CONVERTED, null, null))),
                ads(), seesAll());
    }

    private static final Sort NEWEST = Sort.by(Sort.Order.desc("receivedAt"), Sort.Order.desc("id"));

    @Transactional
    public Item setStatus(Long id, MetaLeadStatus status) {
        if (status == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a status");
        MetaLead lead = mine(id);
        lead.setStatus(status);
        return items(List.of(leads.save(lead))).getFirst();
    }

    @Transactional
    public void delete(Long id) {
        MetaLead lead = mine(id);
        em.createQuery("delete from LeadAssignment a where a.leadType = :t and a.entityId = :id").setParameter("t", LeadType.META).setParameter("id", id).executeUpdate();
        em.createQuery("delete from LeadRemark r where r.leadType = :t and r.entityId = :id").setParameter("t", LeadType.META).setParameter("id", id).executeUpdate();
        // The next check would bring it back, so only its number and an empty shell stay
        lead.setFullName(DELETED);
        lead.setMobile(null);
        lead.setEmail(null);
        lead.setCity(null);
        lead.setAnswers(null);
        leads.save(lead);
    }

    private static final String DELETED = "[deleted]";

    @Transactional(readOnly = true)
    public AdReport adReport(LocalDate from, LocalDate to) {
        if (!seesAll()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only staff who see all leads can open the ad-wise list");
        if (from.isAfter(to) || from.plusYears(1).isBefore(to)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose dates within one year");
        Map<String, MetaSyncService.AdSpend> spend = Map.of();
        String problem = null;
        try {
            spend = sync.spend(from, to);
        } catch (MetaException e) {
            problem = e.getMessage();
        }
        Map<String, List<MetaLead>> byAd = new LinkedHashMap<>();
        leads.findAll(match(new Filter(null, null, null, from, to)), NEWEST).forEach(l -> byAd.computeIfAbsent(Objects.toString(l.getAdId(), ""), k -> new ArrayList<>()).add(l));
        spend.keySet().forEach(ad -> byAd.putIfAbsent(ad, List.of())); // spent money, no lead
        List<AdRow> rows = new ArrayList<>();
        for (var e : byAd.entrySet()) {
            List<MetaLead> own = e.getValue();
            MetaSyncService.AdSpend s = spend.get(e.getKey());
            String name = s != null ? s.name() : own.stream().map(MetaLead::getAdName).filter(Objects::nonNull).findFirst().orElse(null);
            String campaign = s != null ? s.campaign() : own.stream().map(MetaLead::getCampaignName).filter(Objects::nonNull).findFirst().orElse(null);
            BigDecimal spent = s == null ? null : s.amount();
            rows.add(new AdRow(e.getKey(), name != null ? name : e.getKey().isEmpty() ? "No ad (organic)" : "Ad " + e.getKey(), campaign, spent, own.size(),
                    spent == null || own.isEmpty() ? null : spent.divide(BigDecimal.valueOf(own.size()), 2, java.math.RoundingMode.HALF_UP),
                    own.stream().filter(l -> l.getStatus() != MetaLeadStatus.NEW).count(), own.stream().filter(l -> l.getStatus() == MetaLeadStatus.CONVERTED).count()));
        }
        rows.sort(Comparator.comparingLong(AdRow::leads).reversed());
        return new AdReport(rows, problem);
    }

    @Transactional(readOnly = true)
    public byte[] excel(Filter f) {
        List<Item> rows = items(leads.findAll(match(f), PageRequest.of(0, EXPORT_MAX, NEWEST)).getContent());
        try (SXSSFWorkbook book = new SXSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = book.createSheet("Meta leads");
            line(sheet, 0, "Received", "Name", "Phone", "Email", "City", "Ad", "Campaign", "Form", "Assigned to", "Status", "Answers");
            for (int i = 0; i < rows.size(); i++) {
                Item r = rows.get(i);
                line(sheet, i + 1, r.receivedAt().atZone(IST).toLocalDateTime().toString().replace('T', ' '), r.name(), r.mobile(), r.email(), r.city(), r.adName(), r.campaignName(),
                        r.formName(), r.assignedTo(), r.status().name(), String.join("; ", r.answers().entrySet().stream().map(a -> a.getKey() + ": " + a.getValue()).toList()));
            }
            book.write(out);
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new RuntimeException("The Excel file could not be made. Please try again", e);
        }
    }

    /** Always text cells, so an answer that starts with = is never a formula. */
    private static void line(Sheet sheet, int at, String... values) {
        Row row = sheet.createRow(at);
        for (int i = 0; i < values.length; i++) if (values[i] != null) row.createCell(i).setCellValue(values[i].length() > 32000 ? values[i].substring(0, 32000) : values[i]);
    }

    private MetaLead mine(Long id) {
        return leads.findAll(match(new Filter(null, null, null, null, null)).and((r, q, b) -> b.equal(r.get("id"), id))).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lead not found"));
    }

    private boolean seesAll() {
        return guard.can("LEADS_VIEW");
    }

    private Long me() {
        return staff.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName()).map(CompanyUser::getId).orElse(-1L);
    }

    private Specification<MetaLead> match(Filter f) {
        Long only = seesAll() ? null : me();
        return (r, q, b) -> {
            List<Predicate> all = new ArrayList<>();
            all.add(b.notEqual(r.get("fullName"), DELETED));
            if (only != null) {
                var sub = q.subquery(Long.class);
                var a = sub.from(LeadAssignment.class);
                sub.select(a.get("id")).where(b.equal(a.get("leadType"), LeadType.META), b.equal(a.get("entityId"), r.get("id")), b.equal(a.get("assignedTo").get("id"), only));
                all.add(b.exists(sub));
            }
            if (f.search() != null && !f.search().isBlank()) {
                String like = "%" + f.search().trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                all.add(b.or(b.like(b.lower(r.get("fullName")), like, '\\'), b.like(r.get("mobile"), like, '\\'), b.like(b.lower(r.get("email")), like, '\\')));
            }
            if (f.adId() != null && !f.adId().isBlank()) all.add(b.equal(r.get("adId"), f.adId()));
            if (f.status() != null) all.add(b.equal(r.get("status"), f.status()));
            if (f.from() != null) all.add(b.greaterThanOrEqualTo(r.get("receivedAt"), start(f.from())));
            if (f.to() != null) all.add(b.lessThan(r.get("receivedAt"), start(f.to().plusDays(1))));
            return b.and(all.toArray(Predicate[]::new));
        };
    }

    private List<Ad> ads() {
        return em.createQuery("select l.adId, max(l.adName) from MetaLead l where l.adId is not null and l.fullName <> '[deleted]' group by l.adId order by max(l.adName)", Object[].class).setMaxResults(300)
                .getResultStream().map(r -> new Ad((String) r[0], r[1] == null ? "Ad " + r[0] : (String) r[1])).toList();
    }

    private List<Item> items(List<MetaLead> found) {
        Map<Long, CompanyUser> to = new HashMap<>();
        if (!found.isEmpty()) em.createQuery("select a from LeadAssignment a where a.leadType = :t and a.entityId in :ids", LeadAssignment.class)
                .setParameter("t", LeadType.META).setParameter("ids", found.stream().map(MetaLead::getId).toList()).getResultList()
                .forEach(a -> to.put(a.getEntityId(), a.getAssignedTo()));
        return found.stream().map(l -> {
            CompanyUser u = to.get(l.getId());
            return new Item(l.getId(), l.getFullName(), l.getMobile(), l.getEmail(), l.getCity(), l.getFormName(), l.getAdId(), l.getAdName(), l.getCampaignName(), answers(l),
                    l.getReceivedAt().atZone(ZoneId.systemDefault()).toInstant(), l.getStatus(), u == null ? null : u.getId(), u == null ? null : u.getName());
        }).toList();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> answers(MetaLead l) {
        try {
            return l.getAnswers() == null ? Map.of() : json.readValue(l.getAnswers(), LinkedHashMap.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static LocalDateTime start(LocalDate day) {
        return day.atStartOfDay(IST).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }
}
