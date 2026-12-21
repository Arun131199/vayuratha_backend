package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.Permission;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Fake, changed, old and taken-back tokens must never get in. */
class TokenSecurityTest extends SecurityTestBase {

    private static final String ME = "/api/auth/me";

    @Test
    void missingOrBrokenTokensAreRefused() throws Exception {
        assertEquals(401, call(HttpMethod.GET, ME, null));
        assertEquals(401, call(HttpMethod.GET, ME, "not-a-token"));
        assertEquals(401, call(HttpMethod.GET, ME, "a.b.c"));
    }

    @Test
    void tokenWithChangedUserIdIsRefused() throws Exception {
        User me = customer("me");
        String[] parts = tokenFor(me).split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                .replace("\"userId\":" + me.getId(), "\"userId\":1");
        String forged = parts[0] + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + "." + parts[2];
        assertEquals(401, call(HttpMethod.GET, ME, forged));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRefused() throws Exception {
        User me = customer("me");
        var otherKey = Keys.hmacShaKeyFor("another-key-another-key-another-key-another-key!".getBytes(StandardCharsets.UTF_8));
        String fake = Jwts.builder().subject(me.getEmail()).claim("userId", me.getId()).claim("userType", "MOBILE_USER")
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 60_000)).signWith(otherKey).compact();
        assertEquals(401, call(HttpMethod.GET, ME, fake));

        // a made-up admin token with every permission
        String fakeAdmin = Jwts.builder().subject("hacker@test.local").claim("userId", 1).claim("userType", "COMPANY_USER")
                .claim("role", "SUPER_ADMIN").issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000)).signWith(otherKey).compact();
        assertEquals(401, call(HttpMethod.GET, "/api/admin/customers", fakeAdmin));
    }

    @Test
    void unsignedTokenIsRefused() throws Exception {
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String body = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"x@test.local\",\"userId\":1,\"userType\":\"COMPANY_USER\",\"role\":\"SUPER_ADMIN\"}".getBytes(StandardCharsets.UTF_8));
        assertEquals(401, call(HttpMethod.GET, "/api/admin/customers", header + "." + body + "."));
    }

    @Test
    void deletedCustomerLosesAccessAtOnce() throws Exception {
        User me = customer("leaver");
        String token = tokenFor(me);
        assertEquals(200, call(HttpMethod.GET, ME, token));
        assertEquals(200, call(HttpMethod.DELETE, "/api/auth/account", token));
        assertEquals(401, call(HttpMethod.GET, ME, token));
    }

    @Test
    void blockedCustomerLosesAccessAtOnce() throws Exception {
        User me = customer("blocked");
        String token = tokenFor(me);
        me.setActive(false);
        users.save(me);
        assertEquals(401, call(HttpMethod.GET, ME, token));
    }

    @Test
    void deactivatedStaffLosesAccessAtOnce() throws Exception {
        String token = staffToken("LEAVER", EnumSet.of(Permission.USER_READ));
        assertEquals(200, call(HttpMethod.GET, "/api/admin/auth/me", token));
        String email = jwt.extractEmail(token);
        CompanyUser user = staff.findByEmail(email).orElseThrow();
        user.setActive(false);
        staff.save(user);
        assertEquals(401, call(HttpMethod.GET, "/api/admin/auth/me", token));
    }

    @Test
    void customerAndPilotTokensCannotOpenTheDashboard() throws Exception {
        String customer = tokenFor(customer("cust"));
        String pilot = jwt.generatePilotToken("9" + unique().substring(1), 990_004L);
        for (String token : new String[]{customer, pilot}) {
            assertEquals(403, call(HttpMethod.GET, "/api/admin/customers", token));
            assertEquals(403, call(HttpMethod.GET, "/api/admin/users", token));
            assertEquals(403, call(HttpMethod.GET, "/api/v1/products/orders", token));
            assertEquals(403, call(HttpMethod.POST, "/api/admin/notifications/broadcast", token));
        }
    }
}
