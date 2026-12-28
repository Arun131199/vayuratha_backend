package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enums.Permission;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** The oldest app build that may still be used: staff set it, both apps read it without a login. */
class AppVersionTest extends SecurityTestBase {

    private static final String URL = "/api/v1/admin/app-versions";

    @Test
    void staffSetTheOldestBuildAndTheAppsReadIt() throws Exception {
        String editor = staffToken("web", Set.of(Permission.WEB_SETTINGS_READ, Permission.WEB_SETTINGS_UPDATE));
        try {
            assertThat(save(editor, "{\"minCustomerBuild\":21,\"minPilotBuild\":7}")).isEqualTo(200);
            assertThat(config()).contains("\"minCustomerBuild\":21", "\"minPilotBuild\":7", "eventsTabEnabled");
            assertThat(save(editor, "{\"minCustomerBuild\":-1,\"minPilotBuild\":7}")).isEqualTo(400);
            assertThat(save(editor, "{\"minCustomerBuild\":21}")).isEqualTo(400);
            assertThat(config()).as("a bad value changes nothing").contains("\"minCustomerBuild\":21", "\"minPilotBuild\":7");
        } finally {
            assertThat(save(editor, "{\"minCustomerBuild\":0,\"minPilotBuild\":0}")).isEqualTo(200);
        }
        assertThat(config()).contains("\"minCustomerBuild\":0", "\"minPilotBuild\":0");
    }

    @Test
    void onlyStaffWithWebSettings() throws Exception {
        String viewer = staffToken("viewer", Set.of(Permission.WEB_SETTINGS_READ));
        assertThat(call(HttpMethod.GET, URL, viewer)).isEqualTo(200);
        assertThat(blocked(save(viewer, "{\"minCustomerBuild\":99,\"minPilotBuild\":99}"))).isTrue();
        assertThat(blocked(call(HttpMethod.GET, URL, tokenFor(customer("c"))))).isTrue();
        assertThat(blocked(call(HttpMethod.PUT, URL, tokenFor(customer("c"))))).isTrue();
        assertThat(blocked(call(HttpMethod.GET, URL, null))).isTrue();
    }

    private int save(String token, String body) throws Exception {
        return mvc.perform(put(URL).header("Authorization", "Bearer " + token).contentType("application/json").content(body))
                .andReturn().getResponse().getStatus();
    }

    private String config() throws Exception {
        return mvc.perform(get("/api/v1/app-config")).andReturn().getResponse().getContentAsString();
    }
}
