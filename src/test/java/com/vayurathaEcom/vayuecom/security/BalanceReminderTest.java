package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.*;
import com.vayurathaEcom.vayuecom.enitity.course.*;
import com.vayurathaEcom.vayuecom.enums.*;
import com.vayurathaEcom.vayuecom.repository.*;
import com.vayurathaEcom.vayuecom.repository.course.*;
import org.json.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Customers who paid only the initial amount get the reminder staff set up; it stops when the rest is paid. */
class BalanceReminderTest extends SecurityTestBase {

    private static final String BASE = "/api/admin/notifications", SEGMENT = "BALANCE_DUE_COURSES";
    @Autowired CoursesRepository courses;
    @Autowired CourseEnrollmentRepository enrollments;
    @Autowired RpcRepository rpcs;
    @Autowired JdbcTemplate jdbc;
    private String staff;

    @BeforeEach
    void setUp() throws Exception {
        staff = staffToken("Push", EnumSet.of(Permission.NOTIFICATION_READ, Permission.NOTIFICATION_SEND));
        jdbc.update("update ecom.notification_rule set enabled = false");
        // only this test's customers owe something
        jdbc.update("update ecom.course_enrollments set amount_paid = total_fee");
        jdbc.update("update ecom.rpc_enrollment set amount_paid = total_fee");
    }

    @AfterEach
    void off() {
        jdbc.update("update ecom.notification_rule set enabled = false");
    }

    private User withPhone(String name) {
        User u = customer(name.replace(" ", ""));
        u.setName(name);
        u.setPushToken("ExponentPushToken[" + unique() + "]");
        return users.save(u);
    }

    private CourseEnrollment course(User u, int fee, int paid, int daysAgo) {
        String n = unique();
        CoursesEntity c = courses.save(CoursesEntity.builder().courseId("C" + n).courseCode("K" + n).courseName("Aerial " + n).courseDescription("d")
                .courseImage("i").coursePrice(BigDecimal.valueOf(fee)).courseCategory("c").courseDuration("2 days").build());
        CourseEnrollment e = enrollments.save(CourseEnrollment.builder().enrollmentId("CE" + n).userId(u.getId()).fullName(u.getName()).email(u.getEmail())
                .mobile(u.getMobile()).course(c).status(EnrollmentStatus.ENROLLED).paymentStatus(PaymentStatus.SUCCESS)
                .totalFee(BigDecimal.valueOf(fee)).amountPaid(BigDecimal.valueOf(paid)).build());
        jdbc.update("update ecom.course_enrollments set enrolled_at = now() - make_interval(days => ?) where id = ?", daysAgo, e.getId());
        return e;
    }

    private void rpc(User u, int fee, int paid, int daysAgo) {
        RpcEnroll r = rpcs.save(RpcEnroll.builder().enrollmentId("RPC" + unique()).userId(u.getId()).username(u.getName()).email(u.getEmail()).mobile(u.getMobile())
                .age("22").gender("Male").address("a").city("c").state("s").postalCode("600001").country("India").status(EnrollmentStatus.ENROLLED)
                .paymentStatus(PaymentStatus.SUCCESS).totalFee(BigDecimal.valueOf(fee)).amountPaid(BigDecimal.valueOf(paid)).build());
        jdbc.update("update ecom.rpc_enrollment set created_at = now() - make_interval(days => ?) where id = ?", daysAgo, r.getId());
    }

    private JSONObject ok(MockHttpServletRequestBuilder r) throws Exception {
        var res = mvc.perform(r.header("Authorization", "Bearer " + staff)).andReturn().getResponse();
        assertThat(res.getStatus()).as(res.getContentAsString()).isEqualTo(200);
        return new JSONObject(res.getContentAsString());
    }

    private void rule(int delay, int repeat, int max) throws Exception {
        ok(put(BASE + "/rules/" + SEGMENT).contentType("application/json").content(new JSONObject().put("enabled", true).put("title", "Pay {balance}")
                .put("body", "Hi {name}, {balance} for {course}").put("delayHours", delay).put("repeatHours", repeat).put("maxReminders", max).put("maxAgeHours", 2160).toString()));
    }

    private int run() throws Exception {
        return ok(post(BASE + "/automation/run?dryRun=false&ignoreWindow=true")).getJSONObject("data").getInt("queued");
    }

    private List<String> sent(User u) {
        return jdbc.queryForList("select body from ecom.notification_log where user_id = ? order by id", String.class, u.getId());
    }

    @Test
    void remindsUntilTheBalanceIsPaid() throws Exception {
        User ravi = withPhone("Ravi Kumar"), full = withPhone("Full"), fresh = withPhone("Fresh"), noPhone = customer("NoPhone");
        CourseEnrollment e = course(ravi, 30000, 5000, 4);
        rpc(ravi, 40000, 2000, 5);
        course(full, 30000, 30000, 4);
        course(fresh, 30000, 5000, 1);
        course(noPhone, 30000, 5000, 4);
        assertThat(run()).as("the rule is off until staff turn it on").isZero();

        rule(72, 48, 2);
        assertThat(run()).isEqualTo(1);
        assertThat(sent(ravi)).hasSize(1);
        assertThat(sent(ravi).getFirst()).startsWith("Hi Ravi, ₹63,000 for Aerial ").endsWith(", RPC training");
        assertThat(sent(full)).isEmpty();
        assertThat(sent(fresh)).as("too early").isEmpty();
        assertThat(run()).as("not again before 48 hours").isZero();

        jdbc.update("update ecom.notification_log set created_at = created_at - interval '50 hours' where user_id = ?", ravi.getId());
        assertThat(run()).isEqualTo(1);
        jdbc.update("update ecom.notification_log set created_at = created_at - interval '40 hours' where user_id = ?", ravi.getId());
        rule(72, 1, 2);
        assertThat(run()).as("2 reminders at most").isZero();

        rule(72, 1, 9);
        e.setAmountPaid(e.getTotalFee());
        enrollments.save(e);
        jdbc.update("update ecom.rpc_enrollment set amount_paid = total_fee where user_id = ?", ravi.getId());
        assertThat(run()).as("paid: no more reminders").isZero();
    }

    @Test
    void staffSeeWhoOwesAndSendByHand() throws Exception {
        User ravi = withPhone("Ravi");
        course(ravi, 30000, 5000, 4);
        JSONObject row = ok(get(BASE + "/audience").param("segment", SEGMENT).param("minAgeHours", "0")).getJSONArray("data").getJSONObject(0);
        assertThat(row.getLong("userId")).isEqualTo(ravi.getId());
        assertThat(row.getInt("balance")).isEqualTo(25000);
        ok(post(BASE + "/send").contentType("application/json").content(new JSONObject().put("segment", SEGMENT).put("userIds", new JSONArray(List.of(ravi.getId())))
                .put("title", "Balance").put("body", "{balance} due").put("minAgeHours", 0).put("force", false).toString()));
        assertThat(sent(ravi)).containsExactly("₹25,000 due");
        assertThat(ok(get(BASE + "/automation/status")).getJSONObject("data").getBoolean("schedulerOn")).isFalse();
        assertThat(call(HttpMethod.GET, BASE + "/automation/status", tokenFor(ravi))).isEqualTo(403);
    }
}
