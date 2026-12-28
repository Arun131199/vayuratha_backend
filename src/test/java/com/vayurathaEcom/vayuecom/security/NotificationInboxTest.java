package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.NotificationLog;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationLogRepository;
import com.vayurathaEcom.vayuecom.serviceImpl.ExpoPushServiceImpl;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** What the admin pushes shows in that customer's bell list, and in nobody else's. */
class NotificationInboxTest extends SecurityTestBase {

    private static final String INBOX = "/api/v1/engagement/notifications";

    @MockitoBean ExpoPushServiceImpl push; // nothing is sent
    @Autowired NotificationLogRepository logs;

    private JSONArray inbox(User user) throws Exception {
        var res = mvc.perform(get(INBOX).header("Authorization", "Bearer " + tokenFor(user))).andReturn().getResponse();
        assertEquals(200, res.getStatus(), res.getContentAsString());
        return new JSONObject(res.getContentAsString()).getJSONArray("data");
    }

    private User customerWithPhone(String name) {
        User user = customer(name);
        user.setPushToken("ExponentPushToken[" + unique() + "]");
        return users.save(user);
    }

    private void saveLog(User user, String segment, String title, LocalDateTime at) {
        NotificationLog row = new NotificationLog();
        row.setUserId(user.getId());
        row.setSegment(segment);
        row.setTitle(title);
        row.setBody("body");
        row.setCreatedAt(at);
        logs.save(row);
    }

    @Test
    void broadcastReachesTheBellList() throws Exception {
        User anu = customerWithPhone("Anu");
        String admin = staffToken("SENDER", EnumSet.of(Permission.NOTIFICATION_READ, Permission.NOTIFICATION_SEND));
        var res = mvc.perform(post("/api/admin/notifications/broadcast").header("Authorization", "Bearer " + admin)
                .contentType("application/json").content(new JSONObject().put("title", "Big offer").put("body", "20% off")
                        .put("imageUrl", "https://img.test/a.png").put("targetScreen", "Store").toString())).andReturn().getResponse();
        assertEquals(200, res.getStatus(), res.getContentAsString());

        JSONObject item = inbox(anu).getJSONObject(0);
        assertEquals("Big offer", item.getString("title"));
        assertEquals("20% off", item.getString("body"));
        assertEquals("Store", item.getString("target"));
        assertEquals("https://img.test/a.png", item.getString("imageUrl"));
        assertTrue(Duration.between(Instant.parse(item.getString("sentAt")), Instant.now()).abs().toMinutes() < 2,
                "the time has its zone, so the phone shows the right time");
    }

    @Test
    void onlyOwnAndRecentOnes() throws Exception {
        User anu = customer("Anu"), balu = customer("Balu");
        saveLog(anu, "CART_PRODUCTS", "Sent before the target column", LocalDateTime.now().minusDays(1));
        saveLog(anu, "CART_PRODUCTS", "Too old", LocalDateTime.now().minusDays(31));

        JSONArray list = inbox(anu);
        assertEquals(1, list.length(), list.toString());
        assertEquals("Cart", list.getJSONObject(0).getString("target"));
        assertEquals(0, inbox(balu).length());

        assertTrue(blocked(call(HttpMethod.GET, INBOX, null)));
        assertTrue(blocked(call(HttpMethod.GET, INBOX, staffToken("STAFF", EnumSet.allOf(Permission.class)))));
    }
}
