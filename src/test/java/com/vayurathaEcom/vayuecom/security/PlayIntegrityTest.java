package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.security.integrity.PlayIntegrityDecoder;
import com.vayurathaEcom.vayuecom.security.integrity.PlayIntegrityService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** ENFORCE: logins, OTPs and payments only from our own app, from Google Play, on a real phone. */
@TestPropertySource(properties = "play.integrity.mode=ENFORCE")
class PlayIntegrityTest extends SecurityTestBase {

    private static final String APP = "com.arun1311.vayurathaecom";
    @MockitoBean PlayIntegrityDecoder google;

    private String verdict(String packageName, String hash, long at, String app, String device) {
        return """
                {"requestDetails":{"requestPackageName":"%s","requestHash":"%s","timestampMillis":"%d"},
                 "appIntegrity":{"appRecognitionVerdict":"%s"},
                 "deviceIntegrity":{"deviceRecognitionVerdict":[%s]}}""".formatted(packageName, hash, at, app, device);
    }

    private void googleSays(String token, String verdict) throws Exception {
        Mockito.doReturn(new ObjectMapper().readTree(verdict)).when(google).decode(anyString(), eq(token));
    }

    private MockHttpServletResponse post(String url, String token, String nonce, String packageName, String body) throws Exception {
        var r = request(HttpMethod.POST, url).contentType("application/json").content(body);
        if (token != null) r.header(PlayIntegrityService.TOKEN, token);
        if (nonce != null) r.header(PlayIntegrityService.NONCE, nonce);
        if (packageName != null) r.header(PlayIntegrityService.PACKAGE, packageName);
        return mvc.perform(r).andReturn().getResponse();
    }

    private boolean blockedByCheck(MockHttpServletResponse r) throws Exception {
        return r.getStatus() == 403 && r.getContentAsString().contains("Google Play");
    }

    private boolean loginBlocked(String token, String nonce, String packageName) throws Exception {
        return blockedByCheck(post("/api/auth/login", token, nonce, packageName, "{\"email\":\"nobody@test.local\",\"password\":\"x\"}"));
    }

    @Test
    void onlyTheGenuineAppGetsThrough() throws Exception {
        long now = System.currentTimeMillis();
        String real = "\"MEETS_BASIC_INTEGRITY\",\"MEETS_DEVICE_INTEGRITY\"";
        String login = "POST /auth/login|";

        googleSays("good", verdict(APP, login + "n1", now, "PLAY_RECOGNIZED", real));
        assertFalse(loginBlocked("good", "n1", APP), "our app");
        assertTrue(loginBlocked("good", "n1", APP), "the same token again");

        assertTrue(loginBlocked(null, null, null), "no token: a script or an old app");
        assertTrue(loginBlocked("good", "n2", APP), "nonce of another request");
        assertTrue(loginBlocked("good", "n1", "com.fake.app"), "another app");

        googleSays("modified", verdict(APP, login + "n3", now, "UNRECOGNIZED_VERSION", real));
        assertTrue(loginBlocked("modified", "n3", APP), "changed app");
        googleSays("emulator", verdict(APP, login + "n4", now, "PLAY_RECOGNIZED", ""));
        assertTrue(loginBlocked("emulator", "n4", APP), "emulator");
        googleSays("old", verdict(APP, login + "n5", now - 600_000, "PLAY_RECOGNIZED", real));
        assertTrue(loginBlocked("old", "n5", APP), "old token");
        googleSays("payment", verdict(APP, "POST /v1/payment/create-order|n6", now, "PLAY_RECOGNIZED", real));
        assertTrue(loginBlocked("payment", "n6", APP), "token made for a payment");
        Mockito.doThrow(new PlayIntegrityDecoder.InvalidTokenException("x")).when(google).decode(anyString(), eq("junk"));
        assertTrue(loginBlocked("junk", "n7", APP), "made-up token");

        // Google down or the daily limit used up: nobody is locked out
        Mockito.doThrow(new IOException("429")).when(google).decode(anyString(), eq("down"));
        assertFalse(loginBlocked("down", "n8", APP));
    }

    @Test
    void otpsPaymentsAndTheDashboard() throws Exception {
        assertTrue(blockedByCheck(post("/api/otp/send", null, null, null, "{\"identifier\":\"9876500000\",\"otpType\":\"MOBILE\"}")));
        assertTrue(blockedByCheck(post("/api/v1/pilot-auth/send-otp", null, null, null, "{\"mobile\":\"9876500000\",\"purpose\":\"LOGIN\"}")));
        Mockito.verify(sms, Mockito.never()).sendOtp(anyString(), anyString());

        String token = tokenFor(customer("Buyer"));
        for (String url : new String[]{"/api/v1/payment/create-order", "/api/v1/service-enrollments/payment/create-order",
                "/api/v1/courses/enrollments/1/payment/create", "/api/v1/rpce-enroll/1/payment/create"}) {
            var r = mvc.perform(request(HttpMethod.POST, url).header("Authorization", "Bearer " + token)
                    .contentType("application/json").content("{}")).andReturn().getResponse();
            assertTrue(blockedByCheck(r), url + " " + r.getStatus());
        }
        // staff use a browser
        assertFalse(blockedByCheck(post("/api/otp/send", null, null, null, "{\"identifier\":\"admin@test.local\",\"otpType\":\"TWO_FACTOR_LOGIN\"}")));
        assertFalse(blockedByCheck(post("/api/admin/auth/login", null, null, null, "{\"email\":\"a@test.local\",\"password\":\"x\"}")));
        assertEquals(200, mvc.perform(request(HttpMethod.GET, "/api/jobs/public")).andReturn().getResponse().getStatus());
    }
}
