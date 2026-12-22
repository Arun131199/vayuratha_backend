package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enums.Permission;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** The dashboard's user edit form loads these flags; a missing one is dropped when the user is saved. */
class StaffPermissionsTest extends SecurityTestBase {

    @Test
    void userDetailsKeepUpdateViewAndSend() throws Exception {
        String admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
        String target = staffToken("MANAGER", EnumSet.of(
                Permission.ORDER_READ, Permission.ORDER_UPDATE, Permission.DASHBOARD_VIEW,
                Permission.LEADS_VIEW, Permission.NOTIFICATION_SEND));
        long id = jwt.extractUserId(target);

        var res = mvc.perform(request(HttpMethod.GET, "/api/admin/users/" + id)
                .header("Authorization", "Bearer " + admin)).andReturn().getResponse();
        res.setCharacterEncoding("UTF-8");
        assertEquals(200, res.getStatus(), res.getContentAsString());

        JSONArray perms = new JSONObject(res.getContentAsString()).getJSONObject("data").getJSONArray("permissions");
        JSONObject order = null, dashboard = null, leads = null, notification = null;
        for (int i = 0; i < perms.length(); i++) {
            JSONObject p = perms.getJSONObject(i);
            switch (p.getString("module")) {
                case "ORDER" -> order = p;
                case "DASHBOARD" -> dashboard = p;
                case "LEADS" -> leads = p;
                case "NOTIFICATION" -> notification = p;
                default -> { }
            }
        }
        assertTrue(order != null && order.getBoolean("canRead") && order.getBoolean("canUpdate"), "ORDER read + update");
        assertTrue(!order.getBoolean("canCreate"), "update is not shown as create");
        assertTrue(dashboard != null && dashboard.getBoolean("canView"), "DASHBOARD view");
        assertTrue(leads != null && leads.getBoolean("canView"), "LEADS view");
        assertTrue(notification != null && notification.getBoolean("canSend"), "NOTIFICATION send");
    }
}
