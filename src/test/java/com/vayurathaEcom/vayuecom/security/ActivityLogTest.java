package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.repository.ActivityLogRepository;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotJobRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Who changed what in the dashboard, and one customer's whole history. */
class ActivityLogTest extends SecurityTestBase {

    private static final String LOG = "/api/v1/admin/activity-log";

    @Autowired ActivityLogRepository logs;
    @Autowired PilotJobRepository bookings;
    @Autowired OrderRepository orders;

    private String send(HttpMethod m, String url, String token, String body) throws Exception {
        var r = request(m, url).header("Authorization", "Bearer " + token).characterEncoding("UTF-8");
        if (body != null) r.contentType("application/json").content(body);
        var res = mvc.perform(r).andReturn().getResponse();
        return res.getStatus() + " " + res.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private ServiceEnrollment booking(String email) {
        return bookings.save(ServiceEnrollment.builder().serviceEnrollmentId("L" + unique()).fullName("C").serviceName("Spray").email(email)
                .mobileNumber("9000000000").bookingDate(LocalDate.now().plusDays(3).toString()).slotTime("10:00 AM").address("x").additionalNotes("x")
                .paymentStatus("PAID").amount(new BigDecimal("1180")).startJobOtp("1234").build());
    }

    @Test
    void aStatusChangeIsWrittenWithOldAndNewValue() throws Exception {
        String admin = staffToken("Meena", EnumSet.allOf(Permission.class));
        ServiceEnrollment b = booking("c@test.local");
        String url = "/api/v1/service-enrollments/" + b.getId() + "/status";
        assertThat(send(HttpMethod.PATCH, url, admin, "{\"status\":\"UNDER_REVIEW\"}")).startsWith("200");
        String seen = send(HttpMethod.GET, LOG + "?search=" + b.getServiceEnrollmentId(), admin, null);
        assertThat(seen).contains("Meena", "Service bookings", "Changed status", "Status: PENDING → UNDER_REVIEW", "\"total\":1");

        long before = logs.count();
        send(HttpMethod.PATCH, "/api/v1/service-enrollments/-5/status", admin, "{\"status\":\"UNDER_REVIEW\"}");
        send(HttpMethod.PATCH, url, admin, "{\"status\":\"NONSENSE\"}");
        send(HttpMethod.POST, "/api/v1/service-enrollments/search", admin, "{\"search\":\"x\",\"page\":0,\"size\":5}");
        send(HttpMethod.GET, LOG, admin, null);
        assertThat(logs.count()).as("failed calls and reading are not changes").isEqualTo(before);
        assertThat(send(HttpMethod.GET, LOG + "?search=%25", admin, null)).as("% is searched as text").contains("\"total\":0");
        assertThat(send(HttpMethod.GET, LOG + "?from=" + LocalDate.now().plusDays(2), admin, null)).contains("\"total\":0");
    }

    @Test
    void customersAreNotLoggedAndSecretsStayOut() throws Exception {
        String admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
        long before = logs.count();
        User c = customer("Plain");
        send(HttpMethod.PATCH, "/api/auth/push-token", tokenFor(c), "{\"token\":null}");
        assertThat(logs.count()).isEqualTo(before);

        assertThat(send(HttpMethod.PATCH, "/api/admin/auth/change-password", admin, "{\"currentPassword\":\"secret\",\"newPassword\":\"NewSecret#12\"}")).startsWith("200");
        String seen = send(HttpMethod.GET, LOG + "?size=5", admin, null);
        assertThat(seen).contains("Changed own password", "Password changed").doesNotContain("NewSecret", "$2a$");
    }

    @Test
    void onlyStaffManagersReadTheLogAndNobodyEditsIt() throws Exception {
        assertThat(send(HttpMethod.GET, LOG, staffToken("m", Set.of(Permission.COMPANY_USER_READ)), null)).startsWith("200");
        assertThat(send(HttpMethod.GET, LOG, staffToken("s", Set.of(Permission.ORDER_READ, Permission.ORDER_UPDATE)), null)).startsWith("403");
        assertThat(send(HttpMethod.GET, LOG, tokenFor(customer("c")), null)).startsWith("403");
        assertThat(call(HttpMethod.GET, LOG, null)).isEqualTo(401);
        assertThat(call(HttpMethod.DELETE, LOG, staffToken("ADMIN", EnumSet.allOf(Permission.class)))).isGreaterThanOrEqualTo(400);
    }

    @Test
    void customerHistoryShowsOnlyWhatStaffMayRead() throws Exception {
        User c = customer("History"), other = customer("Other");
        ServiceEnrollment mine = booking(c.getEmail().toUpperCase()), notMine = booking(other.getEmail());
        Order order = orders.save(Order.builder().orderId("O" + unique()).userId(c.getId()).customerName("H").customerEmail(c.getEmail())
                .customerMobile("9000000000").address("x").city("x").state("x").postalCode("600001").totalAmount(new BigDecimal("500"))
                .orderedAt(LocalDateTime.now()).build());
        String url = "/api/admin/mobile-users/" + c.getId() + "/history";
        String all = send(HttpMethod.GET, url, staffToken("ops", Set.of(Permission.USER_READ, Permission.ORDER_READ, Permission.PRODUCT_READ,
                Permission.COURSE_ENROLLMENT_READ, Permission.RPC_READ, Permission.REPAIR_READ, Permission.JOB_READ)), null);
        assertThat(all).startsWith("200").contains(mine.getServiceEnrollmentId(), order.getOrderId()).doesNotContain(notMine.getServiceEnrollmentId());
        assertThat(send(HttpMethod.GET, url, staffToken("few", Set.of(Permission.USER_READ)), null)).startsWith("200").doesNotContain(order.getOrderId(), mine.getServiceEnrollmentId());
        assertThat(send(HttpMethod.GET, url, staffToken("none", Set.of(Permission.ORDER_READ)), null)).startsWith("403");
        assertThat(send(HttpMethod.GET, url, tokenFor(c), null)).startsWith("403");
    }
}
