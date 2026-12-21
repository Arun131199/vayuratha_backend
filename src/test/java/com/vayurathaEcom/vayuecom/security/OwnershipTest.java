package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.OrderStatus;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** One customer must never read or change another customer's data. */
class OwnershipTest extends SecurityTestBase {

    @Autowired OrderRepository orders;

    /** Every endpoint with {userId} in the URL, e.g. cart, wishlist, addresses, enrollments, referrals. */
    private List<String[]> userIdEndpoints() {
        List<String[]> list = new ArrayList<>();
        var mapping = ctx.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class);
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : mapping.getHandlerMethods().entrySet()) {
            Set<RequestMethod> methods = e.getKey().getMethodsCondition().getMethods();
            if (methods.isEmpty()) methods = Set.of(RequestMethod.GET);
            for (String p : e.getKey().getPatternValues()) {
                if (!p.startsWith("/api") || !p.contains("{userId}")) continue;
                for (RequestMethod m : methods) list.add(new String[]{m.name(), p});
            }
        }
        return list;
    }

    private static String url(String pattern, long userId) {
        return pattern.replace("{userId}", String.valueOf(userId)).replaceAll("\\{[^}]*}", "1");
    }

    @Test
    void customerCannotUseAnotherCustomersUserId() throws Exception {
        User victim = customer("victim");
        String attacker = tokenFor(customer("attacker"));
        List<String[]> endpoints = userIdEndpoints();
        assertFalse(endpoints.isEmpty());

        List<String> open = new ArrayList<>();
        for (String[] ep : endpoints) {
            int status = call(HttpMethod.valueOf(ep[0]), url(ep[1], victim.getId()), attacker);
            if (status != 403) open.add(ep[0] + " " + ep[1] + " -> " + status);
        }
        assertTrue(open.isEmpty(), "A customer reached another customer's data:\n" + String.join("\n", open));
    }

    @Test
    void staffCanLookButCannotChangeACustomersCartWishlistOrAddresses() throws Exception {
        User victim = customer("victim");
        String staffNoPermission = staffToken("NOPERM", EnumSet.noneOf(Permission.class));

        List<String> open = new ArrayList<>();
        for (String[] ep : userIdEndpoints()) {
            if (ep[0].equals("GET")) continue;
            int status = call(HttpMethod.valueOf(ep[0]), url(ep[1], victim.getId()), staffNoPermission);
            if (status != 403) open.add(ep[0] + " " + ep[1] + " -> " + status);
        }
        assertTrue(open.isEmpty(), "Staff changed a customer's own data:\n" + String.join("\n", open));
    }

    @Test
    void customerCanStillUseTheirOwnUserId() throws Exception {
        User me = customer("owner");
        String token = tokenFor(me);
        List<String> blockedOwn = new ArrayList<>();
        for (String[] ep : userIdEndpoints()) {
            if (!ep[0].equals("GET")) continue;
            int status = call(HttpMethod.GET, url(ep[1], me.getId()), token);
            if (status == 401 || status == 403) blockedOwn.add("GET " + ep[1] + " -> " + status);
        }
        // some of these are staff-only reports, so only check the customer's own everyday screens
        for (String own : List.of("/api/v1/cart/", "/api/v1/wishlist/", "/api/v1/users/")) {
            assertTrue(blockedOwn.stream().noneMatch(s -> s.contains(own)),
                    "Customer blocked from own data: " + blockedOwn);
        }
    }

    @Test
    void customerCannotSeeOrCancelAnotherCustomersOrder() throws Exception {
        User victim = customer("victim");
        Order order = orders.save(Order.builder()
                .orderId("TEST-" + unique()).userId(victim.getId())
                .customerName("Victim").customerMobile(victim.getMobile()).customerEmail(victim.getEmail())
                .address("1 Test Street").totalAmount(new BigDecimal("999"))
                .orderStatus(OrderStatus.PENDING).orderedAt(LocalDateTime.now()).build());
        String attacker = tokenFor(customer("attacker"));
        String pilot = jwt.generatePilotToken("9" + unique().substring(1), 990_002L);

        for (String token : List.of(attacker, pilot)) {
            for (String url : List.of(
                    "/api/v1/products/orders/" + order.getId(),
                    "/api/v1/products/orders/" + order.getId() + "/tracking",
                    "/api/v1/products/orders/" + order.getOrderId() + "/invoice")) {
                int status = call(HttpMethod.GET, url, token);
                assertTrue(status == 403 || status == 404, url + " gave " + status);
            }
            int cancel = call(HttpMethod.PATCH, "/api/v1/products/orders/" + order.getId() + "/cancel", token);
            assertTrue(cancel == 403 || cancel == 404, "cancel gave " + cancel);
        }
        assertEquals(OrderStatus.PENDING, orders.findById(order.getId()).orElseThrow().getOrderStatus(),
                "the order must not be cancelled");
        assertEquals(200, call(HttpMethod.GET, "/api/v1/products/orders/" + order.getId(), tokenFor(victim)),
                "the owner can see their order");
    }

    @Test
    void customersAndPilotsCannotEditCompanyProjects() throws Exception {
        String customer = tokenFor(customer("cust"));
        String pilot = jwt.generatePilotToken("9" + unique().substring(1), 990_003L);
        for (String token : List.of(customer, pilot)) {
            assertEquals(403, call(HttpMethod.POST, "/api/v1/projects/1/milestones", token));
            assertEquals(403, call(HttpMethod.PATCH, "/api/v1/projects/1/milestones/1", token));
        }
    }
}
