package com.vayurathaEcom.vayuecom.service.meta;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.vayurathaEcom.vayuecom.enitity.meta.*;
import com.vayurathaEcom.vayuecom.enums.meta.MetaLeadStatus;
import com.vayurathaEcom.vayuecom.repository.meta.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;

/** Connects the Facebook page and brings new leads in every 5 minutes. */
@Slf4j
@Service
@RequiredArgsConstructor
public class MetaSyncService {

    static final long ID = 1L;
    private static final DateTimeFormatter META_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ");
    private static final int PAGE = 100, MAX_PAGES = 50;
    private static final String FIELDS = "id,created_time,ad_id,form_id,field_data";

    private final MetaConfigRepository configs;
    private final MetaFormRepository forms;
    private final MetaLeadRepository leads;
    private final MetaGraphClient graph;
    private final MetaTokenCipher cipher;
    private final LeadShareService share;
    private final ObjectMapper json = new ObjectMapper();
    private final ReentrantLock running = new ReentrantLock();

    /** Spending per ad, kept for a short time because Meta limits how often it may be asked. */
    private record Spent(Instant at, Map<String, AdSpend> byAd) {}
    public record AdSpend(String name, String campaign, java.math.BigDecimal amount) {}
    private final Map<String, Spent> spending = new java.util.concurrent.ConcurrentHashMap<>();

    public MetaConfig config() {
        return configs.findById(ID).orElseGet(() -> MetaConfig.builder().id(ID).build());
    }

    /** Checks the connection first, so a wrong token is never saved. token null keeps the saved one. */
    @org.springframework.transaction.annotation.Transactional
    public void connect(String pageId, String adAccountId, String token) {
        String page = digits(pageId, "Facebook Page ID");
        String account = adAccountId == null || adAccountId.isBlank() ? null : digits(adAccountId.trim().replaceFirst("^act_", ""), "Ad account ID");
        MetaConfig c = config();
        String locked = token == null || token.isBlank() ? c.getAccessTokenCipher() : cipher.lock(token.trim());
        if (locked == null) throw bad("Enter the access token");
        try {
            JsonNode found = graph.get(page, Map.of("fields", "name,access_token"), cipher.open(locked));
            boolean otherPage = !page.equals(c.getPageId());
            c.setPageId(page);
            c.setPageName(found.path("name").asText(null));
            c.setAdAccountId(account);
            c.setAccessTokenCipher(locked);
            c.setLastError(null);
            if (otherPage) forms.deleteAll();
            loadForms(page, pageToken(found, locked));
            spending.clear();
            configs.save(c);
        } catch (MetaException e) {
            throw bad(e.getMessage());
        }
    }

    public void disconnect() {
        MetaConfig c = config();
        c.setAccessTokenCipher(null);
        c.setLastError(null);
        configs.save(c);
    }

    public void enableForms(Set<String> ids) {
        List<MetaForm> all = forms.findAll();
        all.forEach(f -> f.setEnabled(ids.contains(f.getId())));
        forms.saveAll(all);
    }

    @Scheduled(initialDelay = 60_000, fixedDelayString = "${meta.sync.every-ms:300000}")
    void everyFewMinutes() {
        if (config().getAccessTokenCipher() != null) sync();
    }

    /** Brings new leads in. Returns how many. Problems are saved for the Meta Configuration page. */
    public int sync() {
        if (!running.tryLock()) return 0; // already checking
        try {
            MetaConfig c = config();
            if (c.getAccessTokenCipher() == null) throw bad("Connect your Facebook page first");
            int added = 0;
            String problem = null;
            try {
                JsonNode page = graph.get(c.getPageId(), Map.of("fields", "name,access_token"), cipher.open(c.getAccessTokenCipher()));
                String token = pageToken(page, c.getAccessTokenCipher());
                loadForms(c.getPageId(), token);
                for (MetaForm form : forms.findByEnabledTrue()) {
                    try {
                        added += readForm(form, token);
                    } catch (MetaException e) {
                        problem = form.getName() + ": " + e.getMessage(); // the other forms still go on
                    }
                }
            } catch (MetaException e) {
                problem = e.getMessage();
            }
            // Read again: staff may have changed the settings meanwhile
            MetaConfig now = config();
            now.setLastCheckedAt(LocalDateTime.now());
            now.setLastNewLeads(added);
            now.setLastError(problem == null || problem.length() <= 500 ? problem : problem.substring(0, 500));
            configs.save(now);
            if (added > 0) share.sweep();
            return added;
        } finally {
            running.unlock();
        }
    }

    private void loadForms(String page, String token) {
        String after = null;
        for (int i = 0; i < 10; i++) {
            JsonNode res = graph.get(page + "/leadgen_forms", query("id,name,status", after), token);
            for (JsonNode f : res.path("data")) {
                String id = f.path("id").asText();
                String status = f.path("status").asText("");
                MetaForm form = forms.findById(id).orElseGet(() -> MetaForm.builder().id(id).enabled("ACTIVE".equals(status)).build());
                form.setName(cut(f.path("name").asText("Form " + id), 300));
                form.setStatus(status);
                forms.save(form);
            }
            after = next(res);
            if (after == null) return;
        }
    }

    /** Meta gives the newest leads first, so it stops at the first page where everything is already saved. */
    private int readForm(MetaForm form, String token) {
        String fields = FIELDS + ",ad_name,campaign_name";
        String after = null;
        int added = 0;
        for (int i = 0; i < MAX_PAGES; i++) {
            JsonNode res;
            try {
                res = graph.get(form.getId() + "/leads", query(fields, after), token);
            } catch (MetaException e) {
                if (!e.badRequest || fields.equals(FIELDS)) throw e;
                fields = FIELDS; // ad names are extra: without them the ad-wise list uses the ad account's names
                res = graph.get(form.getId() + "/leads", query(fields, after), token);
            }
            int fresh = 0;
            for (JsonNode lead : res.path("data")) if (save(form, lead)) fresh++;
            added += fresh;
            after = next(res);
            if (after == null || fresh == 0) break;
        }
        return added;
    }

    private boolean save(MetaForm form, JsonNode n) {
        String id = n.path("id").asText("");
        if (id.isEmpty() || leads.existsByLeadgenId(id)) return false;
        Map<String, String> a = new LinkedHashMap<>();
        for (JsonNode f : n.path("field_data")) {
            List<String> values = new ArrayList<>();
            f.path("values").forEach(v -> values.add(v.asText()));
            a.put(f.path("name").asText("answer"), String.join(", ", values));
        }
        String name = first(a, "full_name", "name");
        if (name == null) name = String.join(" ", Arrays.asList(Objects.toString(a.get("first_name"), ""), Objects.toString(a.get("last_name"), ""))).trim();
        ObjectNode answers = json.createObjectNode();
        a.forEach(answers::put);
        LocalDateTime now = LocalDateTime.now();
        try {
            leads.save(MetaLead.builder().leadgenId(id).formId(form.getId()).formName(form.getName())
                    .adId(text(n, "ad_id")).adName(cut(text(n, "ad_name"), 300)).campaignName(cut(text(n, "campaign_name"), 300))
                    .fullName(cut(name.isBlank() ? "No name" : name, 200)).mobile(cut(first(a, "phone_number", "phone", "mobile_number", "whatsapp_number"), 40))
                    .email(cut(first(a, "email", "work_email"), 200)).city(cut(first(a, "city"), 150)).answers(answers.toString())
                    .receivedAt(time(n.path("created_time").asText(""), now)).importedAt(now).status(MetaLeadStatus.NEW).build());
            return true;
        } catch (DataIntegrityViolationException e) {
            return false; // saved a moment ago
        }
    }

    /** What each ad spent. Empty when there is no ad account or Meta refuses. */
    public Map<String, AdSpend> spend(LocalDate from, LocalDate to) {
        MetaConfig c = config();
        if (c.getAdAccountId() == null || c.getAccessTokenCipher() == null) throw new MetaException("Add the ad account ID in Meta Configuration to see the amount spent");
        String key = from + "/" + to;
        Spent saved = spending.get(key);
        if (saved != null && saved.at().isAfter(Instant.now().minusSeconds(900))) return saved.byAd();
        Map<String, AdSpend> out = new HashMap<>();
        String after = null;
        for (int i = 0; i < 20; i++) {
            Map<String, String> q = query("ad_id,ad_name,campaign_name,spend", after);
            q.put("level", "ad");
            q.put("time_range", "{\"since\":\"" + from + "\",\"until\":\"" + to + "\"}");
            JsonNode res = graph.get("act_" + c.getAdAccountId() + "/insights", q, cipher.open(c.getAccessTokenCipher()));
            for (JsonNode r : res.path("data"))
                out.put(r.path("ad_id").asText(), new AdSpend(text(r, "ad_name"), text(r, "campaign_name"), new java.math.BigDecimal(r.path("spend").asText("0"))));
            after = next(res);
            if (after == null) break;
        }
        if (spending.size() > 50) spending.clear();
        spending.put(key, new Spent(Instant.now(), out));
        return out;
    }

    private String pageToken(JsonNode page, String locked) {
        String own = page.path("access_token").asText("");
        return own.isEmpty() ? cipher.open(locked) : own; // a page token was given directly
    }

    private static Map<String, String> query(String fields, String after) {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("fields", fields);
        q.put("limit", String.valueOf(PAGE));
        if (after != null) q.put("after", after);
        return q;
    }

    private static String next(JsonNode res) {
        return res.path("paging").has("next") ? res.path("paging").path("cursors").path("after").asText(null) : null;
    }

    private static LocalDateTime time(String raw, LocalDateTime other) {
        try {
            return OffsetDateTime.parse(raw, META_TIME).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        } catch (Exception e) {
            return other;
        }
    }

    private static String first(Map<String, String> answers, String... names) {
        for (String n : names) if (answers.get(n) != null && !answers.get(n).isBlank()) return answers.get(n).trim();
        return null;
    }

    private static String text(JsonNode n, String field) {
        return n.path(field).asText("").isBlank() ? null : n.path(field).asText();
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private static String digits(String value, String what) {
        String v = value == null ? "" : value.trim();
        if (!v.matches("\\d{3,30}")) throw bad(what + " must be a number");
        return v;
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
