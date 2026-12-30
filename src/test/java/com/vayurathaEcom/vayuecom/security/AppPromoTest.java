package com.vayurathaEcom.vayuecom.security;

import com.google.cloud.storage.*;
import com.vayurathaEcom.vayuecom.enums.Permission;
import org.json.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Ads in the customer app: upload to the bucket, who sees what, dates and counts. */
class AppPromoTest extends SecurityTestBase {

    private static final String ADMIN = "/api/v1/admin/app-promos", APP = "/api/v1/app-promos";
    private static final byte[] PNG = "\u0089PNG 0123456789".getBytes(StandardCharsets.ISO_8859_1);
    private static final byte[] MP4 = "0000ftypisom0000moov avc1 data".getBytes(StandardCharsets.ISO_8859_1);
    @Autowired JdbcTemplate jdbc;
    private String staff, customer;
    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from ecom.app_promo_views");
        jdbc.update("delete from ecom.app_promos");
        when(storage.signUrl(any(BlobInfo.class), anyLong(), any(), any(Storage.SignUrlOption.class)))
                .thenAnswer(i -> URI.create("https://bucket.test/" + ((BlobInfo) i.getArgument(0)).getName()).toURL());
        staff = staffToken("Ads", EnumSet.of(Permission.AD_READ, Permission.AD_WRITE, Permission.AD_UPDATE, Permission.AD_DELETE, Permission.ADS_REPORT_VIEW));
        customer = tokenFor(customer("Ravi"));
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder r, String token) throws Exception {
        return mvc.perform(r.header("Authorization", "Bearer " + token)).andReturn().getResponse();
    }

    private MockHttpServletResponse save(HttpMethod method, String url, byte[] file, Map<String, String> change) throws Exception {
        var r = multipart(method, url);
        if (file != null) r.file(new MockMultipartFile("file", "a.bin", "text/plain", file));
        Map<String, String> form = new HashMap<>(Map.of("title", "Pilot course", "buttonText", "View", "target", "COURSES",
                "startDate", today.toString(), "endDate", today.toString()));
        form.putAll(change);
        form.forEach(r::param);
        r.header("Authorization", "Bearer " + staff);
        return mvc.perform(r).andReturn().getResponse();
    }

    private JSONObject data(MockHttpServletResponse r) throws Exception {
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
        return new JSONObject(r.getContentAsString()).optJSONObject("data");
    }

    private JSONArray trips() throws Exception {
        MockHttpServletResponse r = send(get(APP + "/trip"), customer);
        assertThat(r.getStatus()).isEqualTo(200);
        return new JSONObject(r.getContentAsString()).getJSONArray("data");
    }

    /** The only ad, or null */
    private JSONObject trip() throws Exception {
        JSONArray all = trips();
        assertThat(all.length()).isLessThan(2);
        return all.optJSONObject(0);
    }

    @Test
    void everyRunningAdIsSent() throws Exception {
        Set<Long> added = new HashSet<>();
        for (int i = 0; i < 4; i++) added.add(data(save(HttpMethod.POST, ADMIN, i % 2 == 0 ? PNG : MP4, Map.of("title", "Ad " + i))).getLong("id"));
        Set<Long> shown = new HashSet<>();
        JSONArray all = trips();
        for (int i = 0; i < all.length(); i++) shown.add(all.getJSONObject(i).getLong("id"));
        assertThat(shown).isEqualTo(added);
    }

    @Test
    void videoGoesToTheBucketAndIsCounted() throws Exception {
        assertThat(trip()).as("no ad yet").isNull();
        JSONObject ad = data(save(HttpMethod.POST, ADMIN, MP4, Map.of("sponsor", "Agro Shop", "target", "LINK", "linkUrl", "https://shop.test/a")));
        verify(storage).create(argThat((BlobInfo i) -> i.getName().startsWith("app-promos/") && "video/mp4".equals(i.getContentType())), any(byte[].class));
        JSONObject shown = trip();
        assertThat(shown.getBoolean("video")).isTrue();
        assertThat(shown.getString("label")).isEqualTo("Sponsored: Agro Shop");
        assertThat(shown.getString("mediaUrl")).startsWith("https://bucket.test/app-promos/").endsWith(".mp4");

        String one = APP + "/" + ad.getLong("id");
        for (String path : List.of("/seen", "/seen", "/tap")) data(send(post(one + path), customer));
        data(send(post(one + "/seen"), tokenFor(customer("Mala"))));
        JSONObject row = new JSONObject(send(get(ADMIN + "/report?from=" + today + "&to=" + today), staff).getContentAsString()).getJSONArray("data").getJSONObject(0);
        assertThat(List.of(row.getInt("people"), row.getInt("views"), row.getInt("taps"))).containsExactly(2, 3, 1);
    }

    @Test
    void onlyRunningAdsShow() throws Exception {
        long id = data(save(HttpMethod.POST, ADMIN, PNG, Map.of())).getLong("id");
        assertThat(trip().getString("label")).isEqualTo("Vayuratha offer");
        data(send(patch(ADMIN + "/" + id + "/active?on=false"), staff));
        assertThat(trip()).isNull();
        data(send(patch(ADMIN + "/" + id + "/active?on=true"), staff));
        assertThat(data(save(HttpMethod.PUT, ADMIN + "/" + id, null, Map.of("startDate", today.plusDays(1).toString(), "endDate", today.plusDays(2).toString()))).getString("state")).isEqualTo("SCHEDULED");
        assertThat(trip()).isNull();
        verify(storage, never()).delete(any(BlobId.class));
    }

    @Test
    void replacedAndDeletedFilesLeaveTheBucket() throws Exception {
        long id = data(save(HttpMethod.POST, ADMIN, PNG, Map.of())).getLong("id");
        data(save(HttpMethod.PUT, ADMIN + "/" + id, MP4, Map.of()));
        verify(storage, times(1)).delete(argThat((BlobId b) -> b.getName().endsWith(".png")));
        data(send(delete(ADMIN + "/" + id), staff));
        verify(storage, times(1)).delete(argThat((BlobId b) -> b.getName().endsWith(".mp4")));
    }

    @Test
    void badInputIsRefusedWithAReason() throws Exception {
        Map<String, MockHttpServletResponse> cases = new LinkedHashMap<>();
        cases.put("Choose a photo or a video", save(HttpMethod.POST, ADMIN, null, Map.of()));
        cases.put("Only JPG, PNG, WEBP", save(HttpMethod.POST, ADMIN, "<script>alert(1)</script>".getBytes(), Map.of()));
        cases.put("does not play on every phone", save(HttpMethod.POST, ADMIN, "0000ftypisom0000moov hvc1 data".getBytes(), Map.of()));
        cases.put("must start with https", save(HttpMethod.POST, ADMIN, PNG, Map.of("target", "LINK", "linkUrl", "javascript:alert(1)")));
        cases.put("start date must be before", save(HttpMethod.POST, ADMIN, PNG, Map.of("endDate", today.minusDays(1).toString())));
        byte[] big = Arrays.copyOf(PNG, 5 * 1024 * 1024 + 1);
        cases.put("5 MB at most", save(HttpMethod.POST, ADMIN, big, Map.of()));
        for (var c : cases.entrySet()) {
            assertThat(c.getValue().getStatus()).as(c.getKey()).isEqualTo(400);
            assertThat(c.getValue().getContentAsString()).contains(c.getKey());
        }
        verify(storage, never()).create(any(BlobInfo.class), any(byte[].class));
    }

    @Test
    void eachPermissionOpensOnlyItsPart() throws Exception {
        String reader = staffToken("Reader", EnumSet.of(Permission.AD_READ));
        String report = ADMIN + "/report?from=" + today + "&to=" + today;
        assertThat(call(HttpMethod.GET, ADMIN, reader)).isEqualTo(200);
        assertThat(call(HttpMethod.GET, report, reader)).isEqualTo(403);
        assertThat(call(HttpMethod.DELETE, ADMIN + "/1", reader)).isEqualTo(403);
        assertThat(call(HttpMethod.GET, ADMIN, customer)).isEqualTo(403);
        assertThat(blocked(call(HttpMethod.GET, APP + "/trip", null))).isTrue();
        assertThat(call(HttpMethod.GET, APP + "/trip", staff)).isEqualTo(403);
    }
}
