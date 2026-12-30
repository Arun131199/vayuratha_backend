package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.*;
import com.vayurathaEcom.vayuecom.enums.pilots.*;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.*;
import org.json.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Status lock, sales report, live map, late pilots and the bell. */
class DashboardToolsTest extends SecurityTestBase {

    @Autowired OrderRepository orders;
    @Autowired PilotJobRepository jobs;
    @Autowired PilotRepository pilots;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private Order order(OrderStatus status, PaymentStatus paid, int amount, LocalDateTime at) {
        Order o = Order.builder().orderId("O" + unique()).userId(1L).customerName("=Asha").customerEmail("a@test.local").customerMobile("9000000000")
                .address("a").city("c").state("s").postalCode("600001").totalAmount(BigDecimal.valueOf(amount))
                .paymentType(PaymentType.values()[0]).paymentStatus(paid).orderStatus(status).orderedAt(at).build();
        o = orders.saveAndFlush(o);
        // The entity always stamps the current time, so the wanted date goes straight into the table
        jdbc.update("update ecom.orders set ordered_at = ? where id = ?", at, o.getId());
        return orders.findById(o.getId()).orElseThrow();
    }

    private MockHttpServletResponse get(String token, String url) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url).header("Authorization", "Bearer " + token)).andReturn().getResponse();
    }

    private int setStatus(String token, Order o, String status) throws Exception {
        return mvc.perform(patch("/api/v1/products/orders/" + o.getId() + "/status").header("Authorization", "Bearer " + token)
                .contentType("application/json").content("{\"orderStatus\":\"" + status + "\"}")).andReturn().getResponse().getStatus();
    }

    @Test
    void aDeliveredOrderCannotGoBack() throws Exception {
        String token = staffToken("Orders", EnumSet.of(Permission.ORDER_UPDATE));
        Order o = order(OrderStatus.SHIPPED, PaymentStatus.SUCCESS, 100, LocalDateTime.now());
        assertEquals(200, setStatus(token, o, "PROCESSING"), "open orders move freely");
        assertEquals(200, setStatus(token, o, "DELIVERED"));
        assertEquals(409, setStatus(token, o, "PENDING"));
        assertEquals(409, setStatus(token, o, "CANCELLED"));
        assertEquals(OrderStatus.DELIVERED, orders.findById(o.getId()).orElseThrow().getOrderStatus());
        assertEquals(200, setStatus(token, o, "RETURNED"));
        assertEquals(409, setStatus(token, o, "DELIVERED"));
    }

    @Test
    void reportCountsSalesRefundsAndGst() throws Exception {
        String token = staffToken("Report", EnumSet.of(Permission.SALES_REPORT_VIEW));
        // Its own old month, so other tests and earlier runs do not add to it
        int year = 1000 + new Random().nextInt(980);
        LocalDateTime day = LocalDateTime.of(year, 3, 10, 12, 0);
        order(OrderStatus.DELIVERED, PaymentStatus.SUCCESS, 1180, day);
        order(OrderStatus.PENDING, PaymentStatus.PENDING, 999, day);
        Order back = order(OrderStatus.CANCELLED, PaymentStatus.REFUNDED, 590, day);
        back.setRefundAmount(BigDecimal.valueOf(590));
        back.setRefundedAt(day.plusDays(1));
        orders.saveAndFlush(back);
        String range = "?from=" + year + "-03-01&to=" + year + "-03-31";

        var res = get(token, "/api/v1/dashboard/sales-report" + range);
        assertEquals(200, res.getStatus(), res.getContentAsString());
        JSONObject d = new JSONObject(res.getContentAsString()).getJSONObject("data");
        assertEquals(1770, d.getDouble("sales"));
        assertEquals(590, d.getDouble("refunds"));
        assertEquals(180, d.getDouble("gst"));
        assertEquals(1000, d.getDouble("net"));
        assertEquals(4, d.getJSONArray("lines").length());

        var file = get(token, "/api/v1/dashboard/sales-report/excel" + range);
        assertEquals(200, file.getStatus());
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(file.getContentAsByteArray()))) {
            var tx = book.getSheet("Transactions");
            assertEquals(4, tx.getPhysicalNumberOfRows(), "header, two sales, one refund");
            assertEquals(org.apache.poi.ss.usermodel.CellType.STRING, tx.getRow(1).getCell(4).getCellType(), "a name is never a formula");
            assertEquals(-590, tx.getRow(3).getCell(7).getNumericCellValue());
        }
        assertEquals(403, get(staffToken("None", EnumSet.of(Permission.ORDER_READ, Permission.DASHBOARD_VIEW)), "/api/v1/dashboard/sales-report" + range).getStatus());
        assertEquals(400, get(token, "/api/v1/dashboard/sales-report?from=2026-02-01&to=2026-01-01").getStatus());
    }

    private ServiceEnrollment job(Pilot p, LocalDateTime start, PilotJobStatus status) {
        ServiceEnrollment e = new ServiceEnrollment();
        e.setServiceEnrollmentId("SE" + unique());
        e.setFullName("Asha"); e.setServiceName("Spray"); e.setEmail("a@test.local"); e.setMobileNumber("9000000000"); e.setAddress("Farm"); e.setAdditionalNotes("");
        e.setBookingDate(start.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)));
        e.setSlotTime(start.format(DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)));
        e.setServiceId(1L); e.setAmount(BigDecimal.TEN); e.setPaymentStatus("PAID");
        e.setAssignedPilotId(p.getId()); e.setAssignedPilotName(p.getFullName()); e.setPilotJobStatus(status);
        e.setSiteLat(12.9); e.setSiteLng(80.2);
        e.setCreatedAt(LocalDateTime.now()); e.setUpdatedAt(LocalDateTime.now());
        return jobs.saveAndFlush(e);
    }

    @Test
    void mapShowsPilotsAndLateJobs() throws Exception {
        Pilot p = new Pilot();
        p.setFullName("Ravi" + unique()); p.setMobile(unique()); p.setStatus(PilotStatus.APPROVED); p.setOnline(true);
        p.setLat(12.95); p.setLng(80.1); p.setLocationUpdatedAt(LocalDateTime.now());
        p.setCreatedAt(LocalDateTime.now()); p.setUpdatedAt(LocalDateTime.now());
        p = pilots.saveAndFlush(p);
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
        ServiceEnrollment late = job(p, now.minusMinutes(45), PilotJobStatus.ASSIGNED);
        ServiceEnrollment reached = job(p, now.minusMinutes(45), PilotJobStatus.ARRIVED);
        ServiceEnrollment later = job(p, now.plusDays(2), PilotJobStatus.ASSIGNED);

        String token = staffToken("Map", EnumSet.of(Permission.LIVE_MAP_VIEW, Permission.DASHBOARD_VIEW));
        JSONObject d = new JSONObject(get(token, "/api/v1/admin/pilots/live").getContentAsString()).getJSONObject("data");
        Map<String, JSONObject> byCode = new HashMap<>();
        for (int i = 0; i < d.getJSONArray("jobs").length(); i++) byCode.put(d.getJSONArray("jobs").getJSONObject(i).getString("code"), d.getJSONArray("jobs").getJSONObject(i));
        assertTrue(byCode.get(late.getServiceEnrollmentId()).getInt("lateMinutes") >= 44);
        assertTrue(byCode.get(reached.getServiceEnrollmentId()).isNull("lateMinutes"));
        assertFalse(byCode.containsKey(later.getServiceEnrollmentId()));
        assertTrue(d.getJSONArray("pilots").toString().contains(p.getFullName()));

        JSONArray attention = new JSONObject(get(token, "/api/v1/dashboard/insights").getContentAsString()).getJSONObject("data").getJSONArray("attention");
        assertEquals("LATE_PILOTS", attention.getJSONObject(0).getString("key"));
        assertEquals(403, get(staffToken("Shop", EnumSet.of(Permission.PILOT_READ, Permission.SERVICE_ENROLLMENT_READ)), "/api/v1/admin/pilots/live").getStatus());
    }

    @Autowired com.vayurathaEcom.vayuecom.config.PermissionConstraintMigration migration;

    @Test
    void rolesKeepTheirPagesWhenAPageGetsItsOwnPermission() {
        Long old = roles.save(com.vayurathaEcom.vayuecom.enitity.Role.builder().name("Old" + unique())
                .permissions(EnumSet.of(Permission.SERVICE_ENROLLMENT_READ)).build()).getId();
        jdbc.update("delete from ecom.role_permissions where permission like 'PILOT\\_%'");
        jdbc.update("delete from ecom.company_user_permissions where permission like 'PILOT\\_%'");
        migration.run(null);
        assertTrue(roles.findById(old).orElseThrow().getPermissions().contains(Permission.PILOT_READ));
        assertFalse(roles.findById(old).orElseThrow().getPermissions().contains(Permission.PILOT_UPDATE));

        jdbc.update("delete from ecom.role_permissions where role_id = ? and permission = 'PILOT_READ'", old);
        roles.save(com.vayurathaEcom.vayuecom.enitity.Role.builder().name("Has" + unique()).permissions(EnumSet.of(Permission.PILOT_READ)).build());
        migration.run(null);
        assertFalse(roles.findById(old).orElseThrow().getPermissions().contains(Permission.PILOT_READ), "a removed tick stays removed");
    }

    @Test
    void bellShowsOnlyWhatTheRoleCanRead() throws Exception {
        Order o = order(OrderStatus.PENDING, PaymentStatus.PENDING, 10, LocalDateTime.now().plusSeconds(5));
        String all = get(staffToken("Orders", EnumSet.of(Permission.ORDER_READ)), "/api/v1/admin/new-work").getContentAsString();
        assertTrue(all.contains("PRODUCT-" + o.getId()), all);
        assertEquals(0, new JSONObject(get(staffToken("Shop", EnumSet.of(Permission.PRODUCT_READ)), "/api/v1/admin/new-work").getContentAsString()).getJSONArray("data").length());
        assertTrue(blocked(get(tokenFor(customer("Anu")), "/api/v1/admin/new-work").getStatus()));
    }
}
