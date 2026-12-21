package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.ScoreCoupon;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.repository.mobiletest.ScoreCouponRepository;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Dashboard coupon codes may use any VAYURATHA code, even one the mobile test gives out (e.g. VAYURATHA50).
 * When both exist, a customer holding the valid test reward gets the reward on courses and products;
 * everyone else, and every RPC booking, gets the dashboard coupon.
 */
class PromoCouponCodeTest extends SecurityTestBase {

    @Autowired ScoreCouponRepository scoreCoupons;
    @Autowired JdbcTemplate db;

    private String body(String code, int percent) {
        return "{\"code\":\"" + code + "\",\"title\":\"Offer\",\"discountType\":\"PERCENT\",\"discountValue\":" + percent + ","
                + "\"appliesTo\":[\"RPC\",\"PRODUCT\",\"COURSE\"],\"welcomeOffer\":false,\"newUsersOnly\":false}";
    }

    private JSONObject send(HttpMethod m, String url, String token, String json) throws Exception {
        var res = mvc.perform(request(m, url).contentType("application/json").content(json)
                .header("Authorization", "Bearer " + token)).andReturn().getResponse();
        res.setCharacterEncoding("UTF-8");
        return new JSONObject(res.getContentAsString()).put("_status", res.getStatus());
    }

    private int discountFor(User user, String code, String target) throws Exception {
        JSONObject r = send(HttpMethod.POST, "/api/mobile/coupons/check", tokenFor(user),
                new JSONObject().put("code", code).put("target", target).put("amount", 1000).toString());
        assertEquals(200, r.getInt("_status"), r.toString());
        return r.getJSONObject("data").getInt("discountAmount");
    }

    @Test
    void anyVayurathaCodeCanBeSaved() throws Exception {
        String admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
        String n = unique().substring(0, 5);
        JSONObject ok = send(HttpMethod.POST, "/api/admin/promo-coupons", admin, body("VAYURATHA1" + n, 10));
        assertEquals(200, ok.getInt("_status"), ok.toString());
        long id = ok.getJSONObject("data").getLong("id");
        JSONObject updated = send(HttpMethod.PUT, "/api/admin/promo-coupons/" + id, admin, body("VAYURATHA2" + n, 10));
        assertEquals(200, updated.getInt("_status"), updated.toString());
    }

    @Test
    void sameCodeAsTestRewardGoesToTheRightPerson() throws Exception {
        // test DB only: start clean for this code
        db.update("delete from ecom.promo_coupons where upper(code) = 'VAYURATHA50'");
        db.update("delete from ecom.score_coupon where upper(code) = 'VAYURATHA50'");

        String admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
        JSONObject saved = send(HttpMethod.POST, "/api/admin/promo-coupons", admin, body("VAYURATHA50", 10));
        assertEquals(200, saved.getInt("_status"), saved.toString());

        User winner = customer("winner");     // scored in the mobile test and holds Vayuratha50 (50% off)
        ScoreCoupon reward = new ScoreCoupon();
        reward.setCode("Vayuratha50");
        reward.setUserId(winner.getId());
        reward.setAttemptId(Long.parseLong(unique()));
        reward.setDiscountPercent(50);
        reward.setExpiresAt(Instant.now().plus(10, ChronoUnit.DAYS));
        reward.setUsed(false);
        scoreCoupons.save(reward);

        User other = customer("other");       // never took the test

        assertEquals(500, discountFor(winner, "VAYURATHA50", "PRODUCT"), "winner gets the 50% test reward");
        assertEquals(500, discountFor(winner, "VAYURATHA50", "COURSE"), "winner gets the 50% test reward");
        assertEquals(100, discountFor(winner, "VAYURATHA50", "RPC"), "test rewards don't work on RPC: dashboard 10%");
        assertEquals(100, discountFor(other, "VAYURATHA50", "PRODUCT"), "others get the dashboard 10%");

        // once the reward is used, the winner gets the dashboard coupon too
        reward.setUsed(true);
        scoreCoupons.save(reward);
        assertEquals(100, discountFor(winner, "VAYURATHA50", "PRODUCT"));
    }
}
