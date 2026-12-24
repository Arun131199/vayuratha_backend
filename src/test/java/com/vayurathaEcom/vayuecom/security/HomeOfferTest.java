package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.Permission;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** The Home banner: only coupons marked "Show on Home", and only while this customer can still use them. */
class HomeOfferTest extends SecurityTestBase {

    @Autowired JdbcTemplate db;
    private String admin;

    @BeforeEach
    void setUp() {
        db.update("update ecom.promo_coupons set show_on_home = false"); // test DB only
        admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
    }

    private JSONObject send(HttpMethod m, String url, String token, JSONObject json) throws Exception {
        var r = request(m, url);
        if (json != null) r.contentType("application/json").content(json.toString());
        if (token != null) r.header("Authorization", "Bearer " + token);
        var res = mvc.perform(r).andReturn().getResponse();
        res.setCharacterEncoding("UTF-8");
        assertEquals(200, res.getStatus(), res.getContentAsString());
        return new JSONObject(res.getContentAsString());
    }

    private JSONObject coupon(String code) throws Exception {
        return new JSONObject().put("code", code + unique()).put("title", "Offer " + code).put("discountType", "PERCENT")
                .put("discountValue", 10).put("appliesTo", new JSONArray().put("PRODUCT")).put("showOnHome", true);
    }

    private JSONObject save(JSONObject body) throws Exception {
        return send(HttpMethod.POST, "/api/admin/promo-coupons", admin, body).getJSONObject("data");
    }

    private JSONArray offers(String token) throws Exception {
        return send(HttpMethod.GET, "/api/mobile/coupons/home", token, null).getJSONArray("data");
    }

    private List<String> titles(String token) throws Exception {
        List<String> out = new ArrayList<>();
        JSONArray a = offers(token);
        for (int i = 0; i < a.length(); i++) out.add(a.getJSONObject(i).getString("title").replace("Offer ", ""));
        return out;
    }

    private static String at(int hours) {
        return LocalDateTime.now(ZoneId.of("Asia/Kolkata")).plusHours(hours).withNano(0).toString();
    }

    @Test
    void onlyRunningAdvertisedCouponsShowEndingFirstOnTop() throws Exception {
        save(coupon("NOEND"));
        save(coupon("LATER").put("expiresAt", at(48)));
        save(coupon("SOON").put("expiresAt", at(2)));
        save(coupon("PRIVATE").put("showOnHome", false));
        JSONObject oldDashboard = coupon("OLDFORM");
        oldDashboard.remove("showOnHome");
        save(oldDashboard);
        save(coupon("OFF").put("active", false));
        save(coupon("FUTURE").put("startsAt", at(2)));
        save(coupon("ENDED").put("startsAt", at(-4)).put("expiresAt", at(-2)));

        assertEquals(List.of("SOON", "LATER", "NOEND"), titles(null), "guest");
        assertEquals(List.of("SOON", "LATER", "NOEND"), titles(tokenFor(customer("buyer"))), "customer");

        JSONObject soon = offers(null).getJSONObject(0);
        long left = soon.getLong("endsInSeconds");
        assertTrue(left > 7100 && left <= 7200, "about 2 hours left, was " + left);
        assertTrue(offers(null).getJSONObject(2).isNull("endsInSeconds"), "no end date, no countdown");
        assertFalse(soon.has("razorpayRef") || soon.has("createdBy") || soon.has("usedCount"), "no staff details: " + soon);
    }

    @Test
    void usedCouponsDisappearForTheRightPeople() throws Exception {
        long once = save(coupon("ONCE")).getLong("id");
        long full = save(coupon("FULL").put("usageLimit", 1)).getLong("id");
        User buyer = customer("buyer"), other = customer("other");
        use(once, buyer.getId());
        use(full, other.getId());

        assertEquals(List.of(), titles(tokenFor(buyer)), "used one, the other is fully used");
        assertEquals(List.of("ONCE"), titles(tokenFor(other)));
        assertEquals(List.of("ONCE"), titles(null));
    }

    @Test
    void anOlderDashboardDoesNotSwitchTheBannerOff() throws Exception {
        JSONObject body = coupon("KEEP");
        long id = save(body).getLong("id");
        body.remove("showOnHome");
        assertTrue(send(HttpMethod.PUT, "/api/admin/promo-coupons/" + id, admin, body).getJSONObject("data").getBoolean("showOnHome"));
        body.put("showOnHome", false);
        assertFalse(send(HttpMethod.PUT, "/api/admin/promo-coupons/" + id, admin, body).getJSONObject("data").getBoolean("showOnHome"));
        assertEquals(List.of(), titles(null));
    }

    private void use(long couponId, Long userId) {
        db.update("insert into ecom.coupon_redemptions (coupon_id, code, user_id, target, status, original_amount, discount_amount, final_amount, created_at) "
                + "values (?, 'X', ?, 'PRODUCT', 'USED', 100, 10, 90, now())", couponId, userId);
    }
}
