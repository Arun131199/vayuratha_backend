package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.service.ReferralService;
import com.vayurathaEcom.vayuecom.serviceImpl.MobileUserAdminService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** The dashboard and its export show the referral code the customer has in the app, not the older one on the user row. */
class ReferralCodeShownTest extends SecurityTestBase {

    @Autowired ReferralService referrals;
    @Autowired MobileUserAdminService admin;

    @Test
    void screenAndExportShowTheAppCode() throws Exception {
        User opened = customer("Opened");
        opened.setReferralCode("X" + unique().substring(0, 7));
        users.save(opened);
        User never = customer("Never");
        never.setReferralCode("Y" + unique().substring(0, 7));
        users.save(never);
        String appCode = referrals.getOrCreateCode(opened.getId());

        String token = staffToken("Support", Set.of(Permission.USER_READ));
        String list = body("/api/auth/users", token);
        String view = body("/api/auth/users/" + opened.getId(), token);
        String csv = new String(admin.exportUsers(ExportType.CSV, List.of(opened.getId(), never.getId())).readAllBytes(),
                StandardCharsets.UTF_8);

        for (String shown : List.of(list, view, csv)) {
            assertThat(shown).contains(appCode).doesNotContain(opened.getReferralCode());
        }
        assertThat(list).doesNotContain(never.getReferralCode());
        assertThat(csv).contains(never.getEmail()).doesNotContain(never.getReferralCode());
    }

    private String body(String url, String token) throws Exception {
        var res = mvc.perform(get(url).header("Authorization", "Bearer " + token)).andReturn().getResponse();
        assertThat(res.getStatus()).isEqualTo(200);
        return res.getContentAsString();
    }
}
