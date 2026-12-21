package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enums.Permission;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A wrong or missing field in a request is the caller's mistake: 400, never a 500 crash. */
class BadInputTest extends SecurityTestBase {

    @Test
    void missingStatusIsA400() throws Exception {
        String admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
        for (String url : new String[]{
                "/api/v1/appointments/1/status",
                "/api/v1/courses/enrollments/1/status",
                "/api/v1/products/replacements/1/status"}) {
            assertEquals(400, call(HttpMethod.PATCH, url, admin), url + " with an empty body");
            assertEquals(400, callWithBody(HttpMethod.PATCH, url, admin, "{\"status\":\"NOT_A_STATUS\"}"), url + " with a wrong status");
        }
    }

    @Test
    void serviceOrderWithoutPackageIsA400() throws Exception {
        String customer = tokenFor(customer("buyer"));
        assertEquals(400, call(HttpMethod.POST, "/api/v1/service-enrollments/payment/create-order", customer));
        assertEquals(400, callWithBody(HttpMethod.POST, "/api/v1/service-enrollments/payment/create-order", customer,
                "{\"packageId\":\"abc\"}"));
    }

    private int callWithBody(HttpMethod method, String url, String token, String json) throws Exception {
        var r = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request(method, url)
                .contentType("application/json").content(json).header("Authorization", "Bearer " + token);
        return mvc.perform(r).andReturn().getResponse().getStatus();
    }
}
