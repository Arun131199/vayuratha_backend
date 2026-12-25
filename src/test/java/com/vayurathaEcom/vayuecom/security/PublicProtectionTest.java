package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.ProductReview;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.ProductReviewRepository;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** What someone without a login can see and do. */
class PublicProtectionTest extends SecurityTestBase {

    @MockitoBean ProductReviewRepository reviews;

    private static String mobile() {
        return "9" + ThreadLocalRandom.current().nextLong(100_000_000L, 999_999_999L);
    }

    private static MockHttpServletRequest from(String direct, String forwarded) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        r.setRemoteAddr(direct);
        if (forwarded != null) r.addHeader("X-Forwarded-For", forwarded);
        return r;
    }

    private MockHttpServletResponse otp(String url, String body) throws Exception {
        return mvc.perform(request(HttpMethod.POST, url).contentType("application/json").content(body)).andReturn().getResponse();
    }

    @Test
    void publicReviewsShowOnlyTheName() throws Exception {
        User user = customer("Reviewer");
        Mockito.when(reviews.findByProductIdAndIsVisibleTrue(anyLong())).thenReturn(List.of(ProductReview.builder()
                .id(1L).userId(user.getId()).userName("Reviewer").userEmail(user.getEmail()).orderId(77L)
                .rating(5).review("Good").isVisible(true).build()));
        String body = mvc.perform(request(HttpMethod.GET, "/api/v1/products/1/reviews")).andReturn().getResponse().getContentAsString();
        JSONObject review = new JSONObject(body).getJSONArray("data").getJSONObject(0);
        assertEquals("Reviewer", review.getString("userName"));
        assertFalse(body.contains(user.getEmail()));
        for (String hidden : new String[]{"userId", "userEmail", "orderId"}) assertTrue(review.isNull(hidden), hidden);
    }

    @Test
    void everyAnswerTellsBrowsersToUseHttps() throws Exception {
        String header = mvc.perform(request(HttpMethod.GET, "/api/v1/products")).andReturn().getResponse().getHeader("Strict-Transport-Security");
        assertNotNull(header);
        assertTrue(header.contains("max-age=31536000"));
    }

    @Test
    void oneMobileGetsSixOtpsAnHourFromBothAppsTogether() {
        OtpSendGuard guard = new OtpSendGuard();
        String m = mobile();
        for (int i = 0; i < 6; i++) guard.acquire(i % 2 == 0 ? m : "+91 " + m, from("127.0.0.1", null));
        var e = assertThrows(ResponseStatusException.class, () -> guard.acquire(m, from("127.0.0.1", null)));
        assertEquals(429, e.getStatusCode().value());
        guard.acquire(mobile(), from("127.0.0.1", null)); // other people are not affected
        guard.release(m);
        guard.acquire(m, from("127.0.0.1", null)); // one was not sent after all
    }

    @Test
    void oneAddressCannotAskForManyNumbers() {
        OtpSendGuard guard = new OtpSendGuard();
        // the caller changes what it claims, nginx adds the real address last
        for (int i = 0; i < 40; i++) guard.acquire(mobile(), from("127.0.0.1", "1.2.3." + i + ", 203.0.113.9"));
        assertThrows(ResponseStatusException.class, () -> guard.acquire(mobile(), from("127.0.0.1", "8.8.8.8, 203.0.113.9")));
        guard.acquire(mobile(), from("127.0.0.1", "203.0.113.10"));
        // the real address is not known: only the limit per mobile applies
        for (int i = 0; i < 60; i++) guard.acquire(mobile(), from("127.0.0.1", null));
        assertNull(OtpSendGuard.clientAddress(from("127.0.0.1", "not-an-address")));
    }

    @Test
    void refusedOtpsAreNotCounted() throws Exception {
        String m = mobile();
        String body = "{\"identifier\":\"" + m + "\",\"otpType\":\"MOBILE\"}";
        assertEquals(200, otp("/api/otp/send", body).getStatus());
        // the 30 second wait refuses these; they must not use up the hour
        for (int i = 0; i < 8; i++) {
            var res = otp("/api/otp/send", body);
            assertEquals(429, res.getStatus());
            assertTrue(res.getContentAsString().contains("30 seconds"), res.getContentAsString());
        }
        Mockito.verify(sms, Mockito.times(1)).sendOtp(eq(m), anyString());
        // unknown pilot: no OTP sent, a clear answer
        assertEquals(404, otp("/api/v1/pilot-auth/send-otp", "{\"mobile\":\"" + mobile() + "\",\"purpose\":\"LOGIN\"}").getStatus());
    }
}
