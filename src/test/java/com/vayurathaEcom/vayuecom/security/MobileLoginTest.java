package com.vayurathaEcom.vayuecom.security;

import com.google.api.client.googleapis.auth.oauth2.*;
import com.vayurathaEcom.vayuecom.enitity.User;
import org.json.JSONObject;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Login with mobile + OTP, and the number a Google login must verify. */
class MobileLoginTest extends SecurityTestBase {

    @MockitoBean GoogleIdTokenVerifier google;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.vayurathaEcom.vayuecom.config.GoogleMobileMigration migration;

    private static String number() {
        return "9" + ThreadLocalRandom.current().nextLong(100_000_000L, 999_999_999L);
    }

    private User registered(String mobile) {
        User u = customer("Anu");
        u.setMobile(mobile);
        return users.save(u);
    }

    private MockHttpServletResponse call(String path, String token, JSONObject body) throws Exception {
        var req = post(path).contentType("application/json").content(body.toString());
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mvc.perform(req).andReturn().getResponse();
    }

    private MockHttpServletResponse login(String mobile, String otp) throws Exception {
        return call("/api/auth/mobile/login", null, new JSONObject().put("mobile", mobile).put("otp", otp));
    }

    private String sentOtp(String mobile) {
        ArgumentCaptor<String> otp = ArgumentCaptor.forClass(String.class);
        verify(sms, atLeastOnce()).sendOtp(eq(mobile), otp.capture());
        return otp.getValue();
    }

    private String askLoginOtp(String mobile) throws Exception {
        var res = call("/api/auth/mobile/send-otp", null, new JSONObject().put("mobile", mobile));
        assertEquals(200, res.getStatus(), res.getContentAsString());
        return sentOtp(mobile);
    }

    private static String wrong(String otp) {
        return otp.equals("123456") ? "654321" : "123456";
    }

    @Test
    void registeredNumberLogsInWithItsOtpOnce() throws Exception {
        String mobile = number();
        User anu = registered(mobile);
        String otp = askLoginOtp(mobile);
        assertEquals(400, login(mobile, wrong(otp)).getStatus());
        assertEquals(400, login(mobile, "").getStatus());

        var res = login(mobile, otp);
        assertEquals(200, res.getStatus(), res.getContentAsString());
        JSONObject data = new JSONObject(res.getContentAsString()).getJSONObject("data");
        assertEquals(anu.getId().longValue(), data.getLong("id"));
        assertFalse(data.getString("refreshToken").isBlank());
        assertEquals(400, login(mobile, otp).getStatus(), "an OTP works once");
    }

    @Test
    void theRightOtpDoesNotHelpAfterFiveWrongOnes() throws Exception {
        String mobile = number();
        registered(mobile);
        String otp = askLoginOtp(mobile);
        for (int i = 0; i < 5; i++) assertEquals(400, login(mobile, wrong(otp)).getStatus());
        assertEquals(429, login(mobile, otp).getStatus());
    }

    @Test
    void unknownAndDisabledNumbersGetNoSms() throws Exception {
        String unknown = number(), blocked = number();
        assertEquals(404, call("/api/auth/mobile/send-otp", null, new JSONObject().put("mobile", unknown)).getStatus());
        User u = registered(blocked);
        u.setActive(false);
        users.save(u);
        assertEquals(403, call("/api/auth/mobile/send-otp", null, new JSONObject().put("mobile", blocked)).getStatus());
        assertEquals(400, call("/api/auth/mobile/send-otp", null, new JSONObject().put("mobile", "GOOGLE_1")).getStatus());
        verify(sms, never()).sendOtp(any(), any());
    }

    private JSONObject googleLogin(String email) throws Exception {
        GoogleIdToken token = mock(GoogleIdToken.class);
        var payload = new GoogleIdToken.Payload().setEmail(email).setEmailVerified(true);
        payload.setSubject("g" + unique());
        payload.set("name", "Google Anu");
        when(token.getPayload()).thenReturn(payload);
        when(google.verify("tok")).thenReturn(token);
        var res = call("/api/auth/google", null, new JSONObject().put("idToken", "tok"));
        assertTrue(res.getStatus() < 300, res.getContentAsString());
        return new JSONObject(res.getContentAsString()).getJSONObject("data");
    }

    private String askOtp(String mobile) throws Exception {
        var res = call("/api/otp/send", null, new JSONObject().put("identifier", mobile).put("otpType", "MOBILE"));
        assertEquals(200, res.getStatus(), res.getContentAsString());
        return sentOtp(mobile);
    }

    @Test
    void googleLoginHasNoNumberUntilItIsVerified() throws Exception {
        String email = "g" + unique() + "@test.local", mobile = number(), taken = number();
        registered(taken);
        JSONObject me = googleLogin(email);
        assertTrue(me.isNull("mobile"), me.toString());
        googleLogin("h" + unique() + "@test.local"); // a second one without a number is fine too
        String token = me.getString("token");
        JSONObject body = new JSONObject().put("mobile", mobile);

        assertEquals(401, call("/api/auth/mobile/verify", null, new JSONObject().put("mobile", mobile).put("otp", "123456")).getStatus());
        String otp = askOtp(mobile);
        assertEquals(400, call("/api/auth/mobile/verify", token, body.put("otp", wrong(otp))).getStatus());
        assertNull(users.findById(me.getLong("id")).orElseThrow().getMobile());
        var ok = call("/api/auth/mobile/verify", token, body.put("otp", otp));
        assertEquals(200, ok.getStatus(), ok.getContentAsString());
        assertEquals(mobile, googleLogin(email).getString("mobile"), "the next Google login does not ask again");

        assertEquals(409, call("/api/auth/mobile/verify", token, new JSONObject().put("mobile", taken).put("otp", askOtp(taken))).getStatus());
        assertEquals(mobile, users.findById(me.getLong("id")).orElseThrow().getMobile());
    }

    @Test
    void oldGoogleIdsAreRemovedAndRealNumbersStay() {
        User old = registered("GOOGLE_" + unique()), real = registered(number());
        migration.run(null);
        assertNull(users.findById(old.getId()).orElseThrow().getMobile());
        assertEquals(real.getMobile(), users.findById(real.getId()).orElseThrow().getMobile());
        assertEquals(0, jdbc.queryForObject("select count(*) from ecom.users where mobile like 'GOOGLE%'", Integer.class));
    }
}
