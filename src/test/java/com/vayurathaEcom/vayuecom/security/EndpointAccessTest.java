package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.Permission;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Calls EVERY /api endpoint of the backend as a guest, a customer, a pilot and a staff member with no
 * permission, and compares who got past security with src/test/resources/security/allowed-endpoints.txt.
 *
 * - A new endpoint that is open to someone not in that file fails the build (a forgotten rule in SecurityConfig).
 * - An endpoint in the file that is now closed also fails, so the file stays true; remove its line.
 * When you add an endpoint on purpose for customers/pilots/guests, add its line to the file.
 *
 * "Got past security" means any answer except 401/403: a 400 or 404 still means the call reached the code.
 */
class EndpointAccessTest extends SecurityTestBase {

    /** Calls that would break the rest of the run. Each one is covered in TokenSecurityTest instead. */
    private static final Set<String> SKIP = Set.of("customer DELETE /api/auth/account");

    @Test
    void onlyTheExpectedPeopleReachEachEndpoint() throws Exception {
        User victim = customer("victim");          // every {id} in a URL points at this customer
        User me = customer("cust");
        String id = String.valueOf(victim.getId());

        Map<String, String> tokens = new LinkedHashMap<>();
        tokens.put("guest", null);
        tokens.put("customer", tokenFor(me));
        tokens.put("pilot", jwt.generatePilotToken("9" + unique().substring(1), 990_001L));
        tokens.put("staff", staffToken("NOPERM", EnumSet.noneOf(Permission.class)));

        Set<String> expected = readAllowed();
        Set<String> actual = new TreeSet<>();
        int endpoints = 0;

        var mapping = ctx.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class);
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : mapping.getHandlerMethods().entrySet()) {
            Set<RequestMethod> methods = e.getKey().getMethodsCondition().getMethods();
            if (methods.isEmpty()) methods = Set.of(RequestMethod.GET);
            for (String pattern : e.getKey().getPatternValues()) {
                if (!pattern.startsWith("/api")) continue;
                String url = pattern.replaceAll("\\{[^}]*}", id).replace("/**", "/x").replace("*", "x");
                for (RequestMethod m : methods) {
                    endpoints++;
                    for (Map.Entry<String, String> who : tokens.entrySet()) {
                        String key = who.getKey() + " " + m + " " + pattern;
                        if (SKIP.contains(key)) {
                            if (expected.contains(key)) actual.add(key);
                            continue;
                        }
                        int status;
                        try {
                            status = call(HttpMethod.valueOf(m.name()), url, who.getValue());
                        } catch (Exception ex) {
                            status = 500; // the call got past security and then failed inside
                        }
                        if (!blocked(status)) actual.add(key);
                    }
                }
            }
        }

        assertTrue(endpoints > 400, "expected to find all endpoints, found " + endpoints);

        Set<String> newlyOpen = new TreeSet<>(actual);
        newlyOpen.removeAll(expected);
        Set<String> nowClosed = new TreeSet<>(expected);
        nowClosed.removeAll(actual);
        if (!newlyOpen.isEmpty() || !nowClosed.isEmpty()) {
            fail("Endpoint access changed.\n"
                    + "Open but NOT in allowed-endpoints.txt (add a SecurityConfig rule, or add the line if this is on purpose):\n  "
                    + String.join("\n  ", newlyOpen)
                    + "\nIn allowed-endpoints.txt but now closed (remove the line):\n  "
                    + String.join("\n  ", nowClosed));
        }
    }

    private Set<String> readAllowed() throws Exception {
        Set<String> lines = new TreeSet<>();
        try (var in = getClass().getResourceAsStream("/security/allowed-endpoints.txt")) {
            if (in == null) fail("src/test/resources/security/allowed-endpoints.txt is missing");
            new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines()
                    .map(String::trim)
                    .filter(l -> !l.isEmpty() && !l.startsWith("#"))
                    .forEach(lines::add);
        }
        return lines;
    }
}
