package com.vayurathaEcom.vayuecom.security;

import com.sun.net.httpserver.HttpServer;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.service.meta.*;
import org.json.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Meta leads and auto-assign. Facebook is replaced by a small local server: no real calls. */
class MetaLeadTest extends SecurityTestBase {

    private static final String API = "/api/v1/admin/meta";
    private static final String TOKEN = "secret-token-123";
    @Autowired LeadShareService share;
    @Autowired MetaSyncService sync;
    @Autowired JdbcTemplate jdbc;
    private final List<String> calls = new CopyOnWriteArrayList<>();
    private final List<JSONObject> facebook = new CopyOnWriteArrayList<>();
    private HttpServer server;
    private boolean oldFields, tokenDead;
    private String admin;

    @BeforeEach
    void setUp() throws Exception {
        for (String t : List.of("meta_leads", "meta_forms", "meta_config", "lead_share_members", "lead_share_rules")) jdbc.update("delete from ecom." + t);
        jdbc.update("delete from ecom.lead_assignments where lead_type = 'META'");
        jdbc.update("delete from ecom.lead_remarks where lead_type = 'META'");
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            String url = URLDecoder.decode(ex.getRequestURI().toString(), StandardCharsets.UTF_8);
            calls.add(url + " auth=" + ex.getRequestHeaders().getFirst("Authorization"));
            int status = 200;
            String out;
            if (tokenDead) { status = 400; out = "{\"error\":{\"code\":190,\"message\":\"expired\"}}"; }
            else if (url.contains("/leadgen_forms")) out = "{\"data\":[{\"id\":\"501\",\"name\":\"RPC form\",\"status\":\"ACTIVE\"},{\"id\":\"502\",\"name\":\"Old\",\"status\":\"ARCHIVED\"}]}";
            else if (url.contains("/leads") && oldFields && url.contains("ad_name")) { status = 400; out = "{\"error\":{\"code\":100,\"message\":\"nonexisting field\"}}"; }
            else if (url.contains("/leads")) out = "{\"data\":" + new JSONArray(facebook) + "}";
            else if (url.contains("/insights")) out = "{\"data\":[{\"ad_id\":\"9\",\"ad_name\":\"Video 1\",\"campaign_name\":\"Dec\",\"spend\":\"200.00\"}]}";
            else out = "{\"name\":\"Vayuratha\",\"access_token\":\"page-token\"}";
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status, out.getBytes().length);
            ex.getResponseBody().write(out.getBytes());
            ex.close();
        });
        server.start();
        ReflectionTestUtils.setField(ReflectionTestUtils.getField(sync, "graph"), "baseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
        admin = staffToken("boss", EnumSet.allOf(Permission.class));
    }

    @AfterEach
    void stop() {
        jdbc.update("delete from ecom.lead_share_rules");
        jdbc.update("delete from ecom.meta_config");
        server.stop(0);
    }

    private void fill(String id, String name, String phone) throws Exception {
        String at = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(1).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ"));
        facebook.addFirst(new JSONObject().put("id", id).put("created_time", at).put("ad_id", "9").put("ad_name", "Video 1").put("campaign_name", "Dec")
                .put("field_data", new JSONArray().put(answer("full_name", name)).put(answer("phone_number", phone)).put(answer("your_city?", "Salem"))));
    }

    private static JSONObject answer(String q, String a) throws Exception {
        return new JSONObject().put("name", q).put("values", new JSONArray().put(a));
    }

    private MockHttpServletResponse send(HttpMethod m, String path, String token, Object body) throws Exception {
        var r = request(m, API + path).header("Authorization", "Bearer " + token);
        if (body != null) r.contentType("application/json").content(body.toString());
        return mvc.perform(r).andReturn().getResponse();
    }

    private JSONObject data(MockHttpServletResponse r) throws Exception {
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
        return new JSONObject(r.getContentAsString()).getJSONObject("data");
    }

    private void connect() throws Exception {
        data(send(HttpMethod.PUT, "/config", admin, new JSONObject().put("pageId", "123456").put("adAccountId", "act_777").put("token", TOKEN)));
    }

    private Long member(String token) {
        return staff.findByEmail(jwt.extractEmail(token)).orElseThrow().getId();
    }

    private void shareWith(Set<String> types, Long... ids) throws Exception {
        JSONObject members = new JSONObject();
        for (Long id : ids) members.put(id.toString(), false);
        data(send(HttpMethod.PUT, "/config/share", admin, new JSONObject().put("on", true).put("remindHours", 2).put("members", members).put("types", new JSONArray(types))));
    }

    @Test
    void leadsComeInOnceAndTheTokenStaysSecret() throws Exception {
        fill("1", "=Asha", "+919000000001");
        connect();
        assertThat(jdbc.queryForObject("select access_token_cipher from ecom.meta_config", String.class)).doesNotContain(TOKEN);
        assertThat(data(send(HttpMethod.POST, "/config/check", admin, null)).getInt("lastNewLeads")).isEqualTo(1);
        var again = send(HttpMethod.POST, "/config/check", admin, null);
        assertThat(data(again).getInt("lastNewLeads")).isZero();
        assertThat(again.getContentAsString()).doesNotContain(TOKEN, "page-token", "ipher");
        assertThat(calls).anySatisfy(c -> assertThat(c).contains("/501/leads", "auth=Bearer page-token"));
        assertThat(calls).noneSatisfy(c -> assertThat(c).contains("/502/leads"));
        assertThat(calls).allSatisfy(c -> assertThat(c.substring(0, c.indexOf(" auth="))).doesNotContain("token-123", "page-token"));

        JSONObject page = data(send(HttpMethod.GET, "/leads", admin, null));
        JSONObject lead = page.getJSONArray("items").getJSONObject(0);
        assertThat(lead.getString("name")).isEqualTo("=Asha");
        assertThat(lead.getString("adName")).isEqualTo("Video 1");
        assertThat(lead.getJSONObject("answers").getString("your_city?")).isEqualTo("Salem");
        assertThat(page.getInt("today")).isEqualTo(1);

        String today = LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
        JSONObject ad = data(send(HttpMethod.GET, "/leads/ads?from=" + today + "&to=" + today, admin, null)).getJSONArray("rows").getJSONObject(0);
        assertThat(ad.getDouble("costPerLead")).isEqualTo(200);
        assertThat(send(HttpMethod.GET, "/leads/export", admin, null).getContentAsByteArray()).isNotEmpty();

        // A deleted lead does not come back with the next check
        assertThat(send(HttpMethod.DELETE, "/leads/" + lead.getLong("id"), admin, null).getStatus()).isEqualTo(200);
        sync.sync();
        assertThat(data(send(HttpMethod.GET, "/leads", admin, null)).getInt("total")).isZero();
    }

    @Test
    void worksWithoutAdNamesAndExplainsADeadToken() throws Exception {
        oldFields = true;
        fill("1", "Asha", "9000000001");
        connect();
        assertThat(sync.sync()).isEqualTo(1);
        tokenDead = true;
        assertThat(sync.sync()).isZero();
        assertThat(data(send(HttpMethod.GET, "/config", admin, null)).getString("lastError")).contains("expired");
        assertThat(send(HttpMethod.PUT, "/config", admin, new JSONObject().put("pageId", "123456").put("token", "wrong")).getStatus()).isEqualTo(400);
        assertThat(send(HttpMethod.PUT, "/config", admin, new JSONObject().put("pageId", "../me").put("token", "x")).getStatus()).isEqualTo(400);
    }

    @Test
    void leadsAreSharedInTurnAndEachMemberSeesOnlyTheirs() throws Exception {
        Set<Permission> sales = EnumSet.of(Permission.META_LEAD_READ, Permission.META_LEAD_UPDATE);
        String a = staffToken("anu", sales), b = staffToken("bala", sales);
        fill("0", "Before", "9111111111");
        connect();
        sync.sync();
        Thread.sleep(1100); // "Before" carries a time one second ahead
        shareWith(Set.of("META"), member(a), member(b));
        fill("1", "One", "+919000000001");
        fill("2", "Two", "9000000002");
        fill("3", "One again", "09000000001");
        assertThat(sync.sync()).isEqualTo(3);

        JSONObject all = data(send(HttpMethod.GET, "/leads", admin, null));
        Map<String, String> who = new HashMap<>();
        Map<String, Long> ids = new HashMap<>();
        for (int i = 0; i < all.getJSONArray("items").length(); i++) {
            JSONObject l = all.getJSONArray("items").getJSONObject(i);
            who.put(l.getString("name"), l.isNull("assignedTo") ? null : l.getString("assignedTo"));
            ids.put(l.getString("name"), l.getLong("id"));
        }
        assertThat(who.get("Before")).as("older leads are left alone").isNull();
        assertThat(who.get("One")).isNotNull().isNotEqualTo(who.get("Two"));
        assertThat(who.get("One again")).as("same phone, same member").isEqualTo(who.get("One"));
        verify(mail, times(3)).sendEmail(anyString(), startsWith("New lead"), anyString());

        String two = who.get("Two").equals("anu") ? a : b, one = two.equals(a) ? b : a;
        assertThat(data(send(HttpMethod.GET, "/leads", two, null)).getInt("total")).isEqualTo(1);
        assertThat(data(send(HttpMethod.GET, "/leads", one, null)).getInt("total")).isEqualTo(2);
        JSONObject status = new JSONObject().put("status", "CONTACTED");
        assertThat(send(HttpMethod.PATCH, "/leads/" + ids.get("Two") + "/status", one, status).getStatus()).isEqualTo(404);
        assertThat(send(HttpMethod.PATCH, "/leads/" + ids.get("Two") + "/status", two, status).getStatus()).isEqualTo(200);
        String bell = mvc.perform(request(HttpMethod.GET, "/api/v1/admin/new-work").header("Authorization", "Bearer " + two)).andReturn().getResponse().getContentAsString();
        assertThat(bell).contains("Two").doesNotContain("One again");

        // Reminder: one mail each, only for leads still New
        jdbc.update("update ecom.lead_assignments set assigned_at = ? where lead_type = 'META'", LocalDateTime.now().minusDays(4));
        LocalDateTime wednesday = LocalDate.now().with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.WEDNESDAY)).atTime(11, 0);
        ReflectionTestUtils.invokeMethod(share, "remind", wednesday);
        ReflectionTestUtils.invokeMethod(share, "remind", wednesday);
        verify(mail, times(2)).sendEmail(anyString(), startsWith("Reminder"), anyString());

        assertThat(blocked(send(HttpMethod.GET, "/config", a, null).getStatus())).isTrue();
        assertThat(blocked(send(HttpMethod.GET, "/leads/export", a, null).getStatus())).isTrue();
        assertThat(blocked(send(HttpMethod.DELETE, "/leads/" + ids.get("Two"), two, null).getStatus())).isTrue();
        assertThat(blocked(send(HttpMethod.GET, "/leads", tokenFor(customer("c")), null).getStatus())).isTrue();
    }

    @Test
    void pausedOrInactiveMembersGetNothingAndRpcIsSharedToo() throws Exception {
        String a = staffToken("anu", EnumSet.of(Permission.RPC_READ)), b = staffToken("bala", EnumSet.of(Permission.RPC_READ));
        CompanyUser gone = staff.findById(member(b)).orElseThrow();
        shareWith(Set.of("RPC"), member(a), gone.getId());
        gone.setActive(false);
        staff.save(gone);
        String n = unique();
        jdbc.queryForList("select 1");
        RpcEnroll e = new RpcEnroll();
        for (var f : RpcEnroll.class.getDeclaredFields()) if (f.getType() == String.class) ReflectionTestUtils.setField(e, f.getName(), "1");
        e.setEnrollmentId("R" + n); e.setMobile(n); e.setEmail(n + "@test.local"); e.setCreatedAt(LocalDateTime.now().plusSeconds(1));
        e = rpcs.saveAndFlush(e);
        assertThat(share.sweep()).isPositive();
        assertThat(jdbc.queryForObject("select assigned_to from ecom.rpc_enrollment where id = ?", Long.class, e.getId())).isEqualTo(member(a));
        assertThat(share.sweep()).isZero();
    }

    @Autowired com.vayurathaEcom.vayuecom.repository.RpcRepository rpcs;

    @Test
    void officeHoursSkipNightsAndSundays() {
        LocalDateTime saturday = LocalDate.of(2026, 12, 26).atTime(18, 0);
        Long minutes = ReflectionTestUtils.invokeMethod(LeadShareService.class, "officeMinutes", saturday, LocalDate.of(2026, 12, 28).atTime(10, 0));
        assertThat(minutes).isEqualTo(60);
    }
}
