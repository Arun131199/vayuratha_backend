package com.vayurathaEcom.vayuecom.security;

import com.google.cloud.storage.*;
import com.razorpay.Order;
import com.razorpay.OrderClient;
import com.vayurathaEcom.vayuecom.enitity.*;
import com.vayurathaEcom.vayuecom.enitity.course.*;
import com.vayurathaEcom.vayuecom.enums.*;
import com.vayurathaEcom.vayuecom.repository.*;
import com.vayurathaEcom.vayuecom.repository.course.*;
import com.vayurathaEcom.vayuecom.service.course.CourseBatchService;
import org.json.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Two courses on one payment (RPC + course, course + course), and an RPC student's papers and certificate. */
class CourseAddOnTest extends SecurityTestBase {

    private static final String RPC = "/api/v1/rpce-enroll", COURSES = "/api/v1/courses";
    @Autowired CoursesRepository courses;
    @Autowired CourseBatchSlotRepository slots;
    @Autowired CourseEnrollmentRepository enrollments;
    @Autowired RpcRepository rpcs;
    @Autowired RpcBatchSlotRepository rpcSlots;
    @Autowired RptoRepository rptos;
    @Autowired CourseBatchService batches;
    @Autowired JdbcTemplate jdbc;

    private User me;
    private String token;
    private CourseBatchSlot agri, mapping;
    private long lastPaise;

    @BeforeEach
    void setUp() throws Exception {
        me = customer("Ravi");
        token = tokenFor(me);
        agri = slot(course("Agri Spraying ", 10000), 5);
        mapping = slot(course("Mapping ", 20000), 5);
        razorpay.orders = mock(OrderClient.class);
        when(razorpay.orders.create(any())).thenAnswer(i -> {
            lastPaise = ((JSONObject) i.getArgument(0)).getLong("amount");
            return new Order(new JSONObject().put("id", "order_" + unique()));
        });
    }

    private CoursesEntity course(String name, int price) {
        String n = unique();
        return courses.save(CoursesEntity.builder().courseId("C" + n).courseCode("K" + n).courseName(name + n).courseDescription("d")
                .courseImage("i").coursePrice(BigDecimal.valueOf(price)).courseCategory("c").courseDuration("2 days").build());
    }

    private CourseBatchSlot slot(CoursesEntity c, int seats) {
        return slots.save(CourseBatchSlot.builder().course(c).batchName("b").startDate(LocalDate.now().plusDays(10)).maxStudents(seats).build());
    }

    private RpcEnroll rpc(Integer initial) {
        String n = unique();
        Rpto rpto = rptos.save(Rpto.builder().name("RPTO " + n).fee(BigDecimal.valueOf(40000))
                .initialAmount(initial == null ? null : BigDecimal.valueOf(initial)).active(true).build());
        RpcBatchSlot s = rpcSlots.save(RpcBatchSlot.builder().rpto(rpto).batchDate(LocalDate.now().plusDays(9)).batchDay(BatchDay.values()[0]).bookedStudents(1).build());
        return rpcs.save(RpcEnroll.builder().enrollmentId("RPC" + n).userId(me.getId()).username("Ravi").email(me.getEmail()).mobile(me.getMobile())
                .age("22").gender("Male").address("a").city("c").state("s").postalCode("600001").country("India").batchSlot(s)
                .slotReservedAt(java.time.LocalDateTime.now()).rpto(rpto).aadhaarCardUrl("https://doc.test/a").status(EnrollmentStatus.PAYMENT_PENDING).build());
    }

    private void coupon(String code, String appliesTo) {
        jdbc.update("""
                insert into ecom.promo_coupons (code, title, discount_type, discount_value, applies_to, active, welcome_offer, new_users_only, show_on_home, per_user_limit, created_at)
                values (?, 't', 'PERCENT', 10, ?, true, false, false, false, 1, now())""", code, appliesTo);
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder r, String who) throws Exception {
        return mvc.perform(r.header("Authorization", "Bearer " + who)).andReturn().getResponse();
    }

    private MockHttpServletResponse upload(String url, byte[] file, String who) throws Exception {
        var r = multipart(HttpMethod.POST, url).file(new MockMultipartFile("file", file));
        r.header("Authorization", "Bearer " + who);
        return mvc.perform(r).andReturn().getResponse();
    }

    private JSONObject ok(MockHttpServletResponse r) throws Exception {
        assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
        return new JSONObject(r.getContentAsString());
    }

    private String order(String url, String... params) throws Exception {
        var r = post(url + "/payment/create");
        for (int i = 0; i < params.length; i += 2) r.param(params[i], params[i + 1]);
        return ok(send(r, token)).getJSONObject("data").getString("razorpayOrderId");
    }

    private JSONObject pay(String base, String enrollmentId, String orderId) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("dummysecret".getBytes(), "HmacSHA256"));
        String sig = HexFormat.of().formatHex(mac.doFinal((orderId + "|pay_1").getBytes()));
        return ok(send(post(base + "/payment/verify").contentType("application/json").content(new JSONObject()
                .put("enrollmentId", enrollmentId).put("razorpayOrderId", orderId).put("razorpayPaymentId", "pay_1")
                .put("razorpaySignature", sig).toString()), token)).getJSONObject("data");
    }

    private CourseEnrollment mine(CourseBatchSlot s) {
        return enrollments.findByUserIdAndCourseId(me.getId(), s.getCourse().getId()).orElseThrow();
    }

    private int seats(CourseBatchSlot s) {
        return slots.findById(s.getId()).orElseThrow().getBookedStudents();
    }

    private Set<Long> offered(String query) throws Exception {
        Set<Long> ids = new HashSet<>();
        JSONArray list = ok(send(get(COURSES + "/add-ons" + query), token)).getJSONArray("data");
        for (int i = 0; i < list.length(); i++) ids.add(list.getJSONObject(i).getLong("id"));
        return ids;
    }

    @Test
    void rpcAndCourseAreOnePaymentWithTheCouponOnBoth() throws Exception {
        RpcEnroll r = rpc(null);
        String code = "T" + unique();
        coupon(code, "COURSE"); // a course coupon works once a course is added
        String url = RPC + "/" + r.getEnrollmentId();
        assertThat(send(post(url + "/payment/create").param("couponCode", code), token).getStatus()).isEqualTo(400);

        String check = new JSONObject().put("code", code).put("target", "RPC").put("amount", 50000).put("withCourse", true).toString();
        assertThat(ok(send(post("/api/mobile/coupons/check").contentType("application/json").content(check), token))
                .getJSONObject("data").getInt("finalAmount")).isEqualTo(45000);

        String orderId = order(url, "couponCode", code, "addOnSlotId", agri.getId().toString());
        assertThat(lastPaise).isEqualTo(45000_00);
        assertThat(seats(agri)).isEqualTo(1);
        JSONObject paid = pay(RPC, r.getEnrollmentId(), orderId);
        assertThat(paid.getBoolean("slotConfirmed")).isTrue();
        assertThat(paid.getBoolean("addOnSlotConfirmed")).isTrue();

        RpcEnroll after = rpcs.findById(r.getId()).orElseThrow();
        assertThat(after.getTotalFee()).isEqualByComparingTo("36000");
        assertThat(after.getAmountPaid()).isEqualByComparingTo("36000");
        assertThat(after.getAddOnCourse()).contains("Agri Spraying");
        CourseEnrollment c = mine(agri);
        assertThat(c.getStatus()).isEqualTo(EnrollmentStatus.ENROLLED);
        assertThat(c.getAmountPaid()).isEqualByComparingTo("9000");
        assertThat(c.getBundleWith()).isEqualTo(r.getEnrollmentId());

        // the app sends the same payment twice: nothing is counted again
        pay(RPC, r.getEnrollmentId(), orderId);
        assertThat(rpcs.findById(r.getId()).orElseThrow().getAmountPaid()).isEqualByComparingTo("36000");
        assertThat(seats(agri)).isEqualTo(1);
        assertThat(offered("")).contains(mapping.getCourse().getId()).doesNotContain(agri.getCourse().getId());
    }

    @Test
    void partPaymentIsForTheRpcOnly() throws Exception {
        RpcEnroll r = rpc(5000);
        String orderId = order(RPC + "/" + r.getEnrollmentId(), "option", "INITIAL", "addOnSlotId", agri.getId().toString());
        assertThat(lastPaise).isEqualTo(15000_00);
        assertThat(pay(RPC, r.getEnrollmentId(), orderId).getInt("balance")).isEqualTo(35000);
        assertThat(mine(agri).getAmountPaid()).isEqualByComparingTo("10000");
    }

    @Test
    void changingOrRemovingTheAddOnGivesTheSeatBack() throws Exception {
        RpcEnroll r = rpc(null);
        String url = RPC + "/" + r.getEnrollmentId();
        order(url, "addOnSlotId", agri.getId().toString());
        order(url, "addOnSlotId", mapping.getId().toString());
        assertThat(List.of(seats(agri), seats(mapping))).containsExactly(0, 1);
        String last = order(url);
        assertThat(lastPaise).isEqualTo(40000_00);
        assertThat(seats(mapping)).isZero();
        pay(RPC, r.getEnrollmentId(), last);
        assertThat(mine(mapping).getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        // a course that was only tried as an add-on is not in My Courses and can still be bought
        assertThat(ok(send(get(COURSES + "/enrollments/user/" + me.getId()), token)).getJSONArray("data").length()).isZero();
        assertThat(ok(send(get(COURSES + "/" + mapping.getCourse().getId()).param("userId", me.getId().toString()), token))
                .getJSONObject("data").getBoolean("enrolled")).isFalse();
    }

    @Test
    void twoCoursesOnOnePayment() throws Exception {
        CourseEnrollment base = start(agri);
        String url = COURSES + "/enrollments/" + base.getEnrollmentId(), code = "T" + unique();
        coupon(code, "COURSE");
        assertThat(offered("?courseId=" + agri.getCourse().getId())).contains(mapping.getCourse().getId()).doesNotContain(agri.getCourse().getId());
        assertThat(send(post(url + "/payment/create").param("addOnSlotId", agri.getId().toString()), token).getStatus()).as("same course twice").isEqualTo(400);
        String orderId = order(url, "couponCode", code, "addOnSlotId", mapping.getId().toString());
        assertThat(lastPaise).isEqualTo(27000_00);
        assertThat(pay(COURSES, base.getEnrollmentId(), orderId).getBoolean("addOnSlotConfirmed")).isTrue();
        assertThat(mine(agri).getAmountPaid()).isEqualByComparingTo("9000");
        assertThat(mine(mapping).getAmountPaid()).isEqualByComparingTo("18000");
        assertThat(ok(send(get(COURSES + "/enrollments/user/" + me.getId()), token)).getJSONArray("data").length()).isEqualTo(2);
    }

    private CourseEnrollment start(CourseBatchSlot s) throws Exception {
        String body = new JSONObject().put("courseId", s.getCourse().getId()).put("fullName", "Ravi").put("email", me.getEmail())
                .put("mobile", "9" + me.getMobile().substring(1)).toString();
        assertThat(send(post(COURSES + "/enroll").contentType("application/json").content(body), token).getStatus()).isLessThan(300);
        CourseEnrollment e = mine(s);
        ok(send(post(COURSES + "/enrollments/" + e.getEnrollmentId() + "/slot").contentType("application/json")
                .content("{\"slotId\":" + s.getId() + "}"), token));
        return e;
    }

    @Test
    void fullBatchStopsTheOrderAndAnExpiredAddOnSeatCanBeChosenAgain() throws Exception {
        CourseBatchSlot full = slot(course("Full ", 100), 1);
        jdbc.update("update ecom.course_batch_slots set booked_students = 1 where id = ?", full.getId());
        RpcEnroll r = rpc(null);
        String url = RPC + "/" + r.getEnrollmentId();
        assertThat(send(post(url + "/payment/create").param("addOnSlotId", full.getId().toString()), token).getStatus()).isEqualTo(409);

        String orderId = order(url, "addOnSlotId", agri.getId().toString());
        jdbc.update("update ecom.course_enrollments set slot_reserved_at = now() - interval '2 days' where id = ?", mine(agri).getId());
        assertThat(batches.releaseExpiredHold(mine(agri).getId())).isTrue();
        assertThat(pay(RPC, r.getEnrollmentId(), orderId).getBoolean("addOnSlotConfirmed")).isFalse();
        assertThat(mine(agri).getStatus()).isEqualTo(EnrollmentStatus.PAYMENT_APPROVED);
    }

    @Test
    void nobodyAddsACourseToSomeoneElsesRpc() throws Exception {
        RpcEnroll r = rpc(null);
        var req = post(RPC + "/" + r.getEnrollmentId() + "/payment/create").param("addOnSlotId", agri.getId().toString());
        assertThat(send(req, tokenFor(customer("Other"))).getStatus()).isEqualTo(404);
        assertThat(seats(agri)).isZero();
    }

    @Test
    void papersAndCertificateShowOnlyToTheirOwner() throws Exception {
        RpcEnroll r = rpc(null);
        byte[] pdf = "%PDF-1.7 x".getBytes();
        when(cloudinary.readDocument("https://doc.test/a")).thenReturn(pdf);
        when(storage.readAllBytes(any(BlobId.class))).thenReturn(pdf);
        when(storage.signUrl(any(BlobInfo.class), anyLong(), any(), any(Storage.SignUrlOption.class)))
                .thenAnswer(i -> URI.create("https://bucket.test/" + ((BlobInfo) i.getArgument(0)).getName()).toURL());
        String staff = staffToken("Rpc", EnumSet.of(Permission.RPC_READ, Permission.RPC_UPDATE)), other = tokenFor(customer("Other"));
        String upload = RPC + "/" + r.getId() + "/certificate", docs = RPC + "/my/documents", cert = docs + "/" + r.getEnrollmentId() + "/certificate";

        assertThat(send(get(docs + "/" + r.getEnrollmentId() + "/aadhaar"), token).getContentType()).isEqualTo("application/pdf");
        assertThat(send(get(docs + "/" + r.getEnrollmentId() + "/aadhaar"), other).getStatus()).isEqualTo(404);
        assertThat(send(get(cert), token).getStatus()).isEqualTo(404);

        assertThat(upload(upload, pdf, token).getStatus()).isEqualTo(403);
        assertThat(upload(upload, "hello".getBytes(), staff).getStatus()).isEqualTo(400);
        JSONObject row = ok(upload(upload, pdf, staff)).getJSONObject("data");
        assertThat(row.has("certificateKey")).isFalse();
        assertThat(row.isNull("certificateAddedAt")).isFalse();

        JSONObject mine = ok(send(get(COURSES + "/certificates/" + me.getId()), token)).getJSONArray("data").getJSONObject(0);
        assertThat(mine.getString("certificateUrl")).startsWith("https://bucket.test/rpc-certificates/").endsWith(".pdf");
        assertThat(ok(send(get(docs), token)).getJSONArray("data").getJSONObject(0).getJSONArray("documents").length()).isEqualTo(2);
        assertThat(ok(send(get(docs), other)).getJSONArray("data").length()).isZero();
        assertThat(send(get(cert), token).getStatus()).isEqualTo(200);
        assertThat(send(get(cert), other).getStatus()).isEqualTo(404);
        assertThat(send(get(RPC + "/" + r.getId() + "/documents/certificate"), staff).getStatus()).isEqualTo(200);

        ok(send(delete(upload), staff));
        verify(storage).delete(any(BlobId.class));
        assertThat(ok(send(get(COURSES + "/certificates/" + me.getId()), token)).getJSONArray("data").length()).isZero();
    }

    private CoursesEntity combo(CoursesEntity first, CoursesEntity second, int price) {
        CoursesEntity c = course("Combo ", price);
        c.setComboFirstId(first.getId());
        c.setComboSecondId(second.getId());
        return courses.save(c);
    }

    @Test
    void rpcComboIsSoldForItsOwnPrice() throws Exception {
        CoursesEntity rpcCourse = course("Remote Pilot Training ", 30900), combo = combo(rpcCourse, agri.getCourse(), 45000);
        RpcEnroll r = rpc(5000);
        String url = RPC + "/" + r.getEnrollmentId(), id = combo.getId().toString(), slot = agri.getId().toString();
        assertThat(send(post(url + "/payment/create").param("comboId", id), token).getStatus()).as("no second batch").isEqualTo(400);
        assertThat(send(post(url + "/payment/create").param("comboId", id).param("addOnSlotId", mapping.getId().toString()), token).getStatus()).as("not in the combo").isEqualTo(409);
        assertThat(seats(mapping)).isZero();

        // 45000 shared by 40000 : 10000
        String part = order(url, "comboId", id, "addOnSlotId", slot, "option", "INITIAL");
        assertThat(lastPaise).isEqualTo(14000_00);
        order(url, "comboId", id, "addOnSlotId", slot);
        assertThat(lastPaise).isEqualTo(45000_00);
        assertThat(pay(RPC, r.getEnrollmentId(), part).getInt("balance")).isEqualTo(31000);
        RpcEnroll after = rpcs.findById(r.getId()).orElseThrow();
        assertThat(after.getTotalFee()).isEqualByComparingTo("36000");
        assertThat(after.getAddOnCourse()).contains("combo: Combo");
        assertThat(mine(agri).getAmountPaid()).isEqualByComparingTo("9000");
    }

    @Test
    void comboOfTwoCoursesTakesACouponAndHidesFromOldApps() throws Exception {
        CoursesEntity combo = combo(agri.getCourse(), mapping.getCourse(), 24000);
        String id = combo.getId().toString(), code = "T" + unique();
        coupon(code, "COURSE");
        String list = send(get(COURSES), token).getContentAsString();
        assertThat(list).doesNotContain(combo.getCourseName());
        assertThat(send(get(COURSES).param("combos", "true"), token).getContentAsString()).contains(combo.getCourseName());
        JSONObject view = ok(send(get(COURSES + "/" + id), token)).getJSONObject("data").getJSONObject("combo");
        assertThat(view.getInt("separately")).isEqualTo(30000);
        assertThat(view.getBoolean("available")).isTrue();
        String direct = new JSONObject().put("courseId", combo.getId()).put("fullName", "R").put("email", me.getEmail()).put("mobile", "9876543210").toString();
        assertThat(send(post(COURSES + "/enroll").contentType("application/json").content(direct), token).getContentAsString()).contains("update the app");

        CourseEnrollment base = start(agri);
        String orderId = order(COURSES + "/enrollments/" + base.getEnrollmentId(), "comboId", id, "addOnSlotId", mapping.getId().toString(), "couponCode", code);
        assertThat(lastPaise).isEqualTo(21600_00);
        pay(COURSES, base.getEnrollmentId(), orderId);
        assertThat(mine(agri).getAmountPaid().add(mine(mapping).getAmountPaid())).isEqualByComparingTo("21600");
        assertThat(mine(mapping).getComboName()).isEqualTo(combo.getCourseName());
        assertThat(ok(send(get(COURSES + "/" + id).param("userId", me.getId().toString()), token)).getJSONObject("data")
                .getJSONObject("combo").getJSONArray("courses").getJSONObject(0).getBoolean("owned")).isTrue();
    }

    @Test
    void staffMakeAComboFromTwoCourses() throws Exception {
        String staff = staffToken("Course", EnumSet.of(Permission.COURSE_WRITE, Permission.COURSE_UPDATE, Permission.COURSE_DELETE)), n = unique();
        CoursesEntity a = agri.getCourse(), b = mapping.getCourse();
        JSONObject c = new JSONObject().put("courseName", "Combo " + n).put("courseCode", n).put("courseDescription", "d").put("coursePrice", 25000)
                .put("courseCategory", "Combo").put("courseDuration", "4 days").put("courseHighlights", new JSONArray(List.of("h"))).put("courseLearnContent", new JSONArray(List.of("l")))
                .put("courseSchedule", new JSONArray("[{\"dayNumber\":1,\"day\":\"Day 1\",\"topic\":\"t\",\"content\":[\"c\"]}]"));
        assertThat(saveCourse(c.put("comboCourseIds", new JSONArray(List.of(a.getId(), a.getId()))), staff).getStatus()).isEqualTo(400);
        var made = saveCourse(c.put("comboCourseIds", new JSONArray(List.of(a.getId(), b.getId()))), staff);
        assertThat(made.getStatus()).as(made.getContentAsString()).isEqualTo(201);
        JSONObject data = new JSONObject(made.getContentAsString()).getJSONObject("data");
        assertThat(data.getString("courseImage")).isEqualTo(a.getCourseImage());
        assertThat(send(delete(COURSES + "/" + a.getId()), staff).getContentAsString()).contains("Delete the combo first");
        clearInvocations(cloudinary);
        ok(send(delete(COURSES + "/" + data.getLong("id")), staff));
        verify(cloudinary, never()).deleteFile(any());
        assertThat(courses.existsById(a.getId())).isTrue();
    }

    private MockHttpServletResponse saveCourse(JSONObject c, String staff) throws Exception {
        var r = multipart(HttpMethod.POST, COURSES).part(new MockPart("data", c.toString().getBytes()));
        r.header("Authorization", "Bearer " + staff);
        return mvc.perform(r).andReturn().getResponse();
    }

    @Test
    void papersShowOnceAndAreUsedAgain() throws Exception {
        when(cloudinary.uploadDocument(any(), any())).thenAnswer(i -> "https://doc.test/" + ((org.springframework.web.multipart.MultipartFile) i.getArgument(0)).getOriginalFilename());
        // the id comes from the number of rows, so rows other tests removed must not clash
        jdbc.update("update ecom.rpc_enrollment set enrollment_id = 'X' || id where enrollment_id ~ '^RPC[0-9]{3,5}$'");
        String first = apply("Ravi", token, null, "tenthMarksheet", "aadhaarCard", "passport");
        String second = apply(" ravi ", token, first, "passport2");
        apply("Friend", token, null, "tenthMarksheet", "aadhaarCard", "passport");
        JSONArray sets = ok(send(get(RPC + "/my/documents"), token)).getJSONArray("data");
        assertThat(sets.length()).as("one set for each student").isEqualTo(2);
        JSONArray mine = sets.getJSONObject(1).getJSONArray("documents");
        assertThat(mine.length()).isEqualTo(3);
        RpcEnroll e = rpcs.findByEnrollmentId(second).orElseThrow();
        assertThat(e.getAadhaarCardUrl()).isEqualTo("https://doc.test/aadhaarCard");
        assertThat(e.getPassportUrl()).isEqualTo("https://doc.test/passport2");
        assertThat(applyRaw("Ravi", tokenFor(customer("Thief")), first).getStatus()).as("someone else's papers").isEqualTo(400);
        assertThat(applyRaw("Ravi", token, null).getStatus()).isEqualTo(400);
    }

    private String apply(String name, String who, String savedFrom, String... files) throws Exception {
        var res = applyRaw(name, who, savedFrom, files);
        assertThat(res.getStatus()).as(res.getContentAsString()).isEqualTo(201);
        return new JSONObject(res.getContentAsString()).getString("data");
    }

    private MockHttpServletResponse applyRaw(String name, String who, String savedFrom, String... files) throws Exception {
        var r = multipart(HttpMethod.POST, RPC + "/enroll");
        for (String f : files) r.file(new MockMultipartFile(f.replace("2", ""), f, "application/pdf", new byte[]{1}));
        Map.of("username", name, "email", me.getEmail(), "mobile", "9876543210", "age", "22", "gender", "Male", "address", "a", "city", "c", "state", "s",
                "postalCode", "600001", "country", "India").forEach(r::param);
        if (savedFrom != null) r.param("savedFrom", savedFrom);
        r.header("Authorization", "Bearer " + who);
        return mvc.perform(r).andReturn().getResponse();
    }

    @Test
    void everyCourseOfTheRemotePilotCategoryIsRpc() throws Exception {
        CoursesEntity small = agri.getCourse(); // its name says nothing about RPC
        assertThat(ok(send(get(COURSES + "/" + small.getId()), token)).getJSONObject("data").getBoolean("rpc")).isFalse();
        small.setCourseCategory("RPC");
        courses.save(small);
        assertThat(ok(send(get(COURSES + "/" + small.getId()), token)).getJSONObject("data").getBoolean("rpc")).isTrue();
        small.setCourseCategory("Remote Pilot Certificate");
        courses.save(small);
        CoursesEntity combo = combo(small, mapping.getCourse(), 50000);
        assertThat(ok(send(get(COURSES + "/" + small.getId()), token)).getJSONObject("data").getBoolean("rpc")).isTrue();
        assertThat(ok(send(get(COURSES + "/" + combo.getId()), token)).getJSONObject("data").getJSONObject("combo").getJSONArray("courses")
                .getJSONObject(0).getBoolean("rpc")).isTrue();
        assertThat(offered("")).as("RPC is never an add-on").contains(mapping.getCourse().getId()).doesNotContain(small.getId());

        RpcEnroll r = rpc(null);
        order(RPC + "/" + r.getEnrollmentId(), "comboId", combo.getId().toString(), "addOnSlotId", mapping.getId().toString());
        assertThat(lastPaise).isEqualTo(50000_00);
    }

    private void initial(CoursesEntity c, int amount) {
        c.setInitialAmount(BigDecimal.valueOf(amount));
        courses.save(c);
    }

    @Test
    void initialAmountNowAndTheBalanceLater() throws Exception {
        CourseEnrollment e = start(agri);
        String url = COURSES + "/enrollments/" + e.getEnrollmentId();
        assertThat(send(post(url + "/payment/create").param("option", "INITIAL"), token).getStatus()).as("not set for this course").isEqualTo(400);
        initial(agri.getCourse(), 2000);
        String first = order(url, "option", "INITIAL");
        assertThat(lastPaise).isEqualTo(2000_00);
        assertThat(pay(COURSES, e.getEnrollmentId(), first).getInt("balance")).isEqualTo(8000);
        initial(agri.getCourse(), 5000); // a later change does not touch this student
        JSONObject row = ok(send(get(COURSES + "/enrollments/user/" + me.getId()), token)).getJSONArray("data").getJSONObject(0);
        assertThat(List.of(row.getInt("totalFee"), row.getInt("amountPaid"), row.getInt("balance"))).containsExactly(10000, 2000, 8000);

        assertThat(send(post(url + "/payment/create").param("option", "BALANCE"), tokenFor(customer("Other"))).getStatus()).isEqualTo(403);
        String rest = order(url, "option", "BALANCE");
        assertThat(lastPaise).isEqualTo(8000_00);
        pay(COURSES, e.getEnrollmentId(), rest);
        assertThat(pay(COURSES, e.getEnrollmentId(), rest).getInt("balance")).isZero(); // sent twice, counted once
        assertThat(mine(agri).getAmountPaid()).isEqualByComparingTo("10000");
        assertThat(send(post(url + "/payment/create").param("option", "BALANCE"), token).getStatus()).isEqualTo(400);
    }

    @Test
    void staffMarkTheBalanceAsReceived() throws Exception {
        initial(agri.getCourse(), 2000);
        CourseEnrollment e = start(agri);
        pay(COURSES, e.getEnrollmentId(), order(COURSES + "/enrollments/" + e.getEnrollmentId(), "option", "INITIAL"));
        String url = COURSES + "/enrollments/" + e.getId() + "/balance-received";
        assertThat(send(patch(url), token).getStatus()).isEqualTo(403);
        String staff = staffToken("Course", EnumSet.of(Permission.COURSE_ENROLLMENT_UPDATE));
        ok(send(patch(url), staff));
        assertThat(mine(agri).balance()).isEqualByComparingTo("0");
        assertThat(send(patch(url), staff).getStatus()).isEqualTo(400);
    }

    @Test
    void eachCourseHasItsOwnInitialAmountAndAComboHasOne() throws Exception {
        initial(agri.getCourse(), 2000);
        RpcEnroll r = rpc(5000);
        String url = RPC + "/" + r.getEnrollmentId(), slot = agri.getId().toString();
        String own = order(url, "option", "INITIAL", "addOnSlotId", slot);
        assertThat(lastPaise).isEqualTo(7000_00);
        CoursesEntity combo = combo(course("Remote Pilot Training ", 30900), agri.getCourse(), 45000);
        initial(combo, 10000);
        String id = combo.getId().toString();
        String part = order(url, "option", "INITIAL", "addOnSlotId", slot, "comboId", id);
        assertThat(lastPaise).isEqualTo(10000_00);
        assertThat(own).isNotEqualTo(part);
        // 10000 shared by 36000 : 9000
        assertThat(pay(RPC, r.getEnrollmentId(), part).getInt("balance")).isEqualTo(28000);
        assertThat(mine(agri).getAmountPaid()).isEqualByComparingTo("2000");
        assertThat(mine(agri).balance()).isEqualByComparingTo("7000");
    }

    @Test
    void staffSetTheInitialAmount() throws Exception {
        String staff = staffToken("Course", EnumSet.of(Permission.COURSE_WRITE, Permission.COURSE_UPDATE)), n = unique();
        JSONObject c = new JSONObject().put("courseName", "Initial " + n).put("courseCode", n).put("courseDescription", "d").put("coursePrice", 25000)
                .put("courseCategory", "Pilot").put("courseDuration", "4 days").put("courseHighlights", new JSONArray(List.of("h"))).put("courseLearnContent", new JSONArray(List.of("l")))
                .put("courseSchedule", new JSONArray("[{\"dayNumber\":1,\"day\":\"Day 1\",\"topic\":\"t\",\"content\":[\"c\"]}]"))
                .put("comboCourseIds", new JSONArray(List.of(agri.getCourse().getId(), mapping.getCourse().getId())));
        assertThat(saveCourse(c.put("initialAmount", 25000), staff).getContentAsString()).contains("less than the course price");
        assertThat(saveCourse(c.put("initialAmount", -5), staff).getStatus()).isEqualTo(400);
        var made = saveCourse(c.put("initialAmount", 5000), staff);
        assertThat(new JSONObject(made.getContentAsString()).getJSONObject("data").getInt("initialAmount")).isEqualTo(5000);
        c.put("courseName", "Initial 0 " + n).put("courseCode", n + "b");
        c.put("comboCourseIds", new JSONArray(List.of(agri.getCourse().getId(), mapping.getCourse().getId())));
        assertThat(new JSONObject(saveCourse(c.put("initialAmount", 0), staff).getContentAsString()).getJSONObject("data").isNull("initialAmount")).isTrue();
    }

    @Test
    void nobodyBooksWithoutLogin() throws Exception {
        RpcEnroll r = rpc(null);
        CourseEnrollment c = start(agri);
        assertThat(mvc.perform(multipart(HttpMethod.POST, RPC + "/enroll")).andReturn().getResponse().getStatus()).isEqualTo(401);
        for (String url : List.of(RPC + "/" + r.getEnrollmentId() + "/payment/create", RPC + "/" + r.getEnrollmentId() + "/slot", COURSES + "/enroll",
                COURSES + "/enrollments/" + c.getEnrollmentId() + "/slot", COURSES + "/enrollments/" + c.getEnrollmentId() + "/payment/create")) {
            assertThat(call(HttpMethod.POST, url, null)).as(url).isEqualTo(401);
        }
        String other = tokenFor(customer("Other"));
        assertThat(call(HttpMethod.POST, RPC + "/" + r.getEnrollmentId() + "/payment/create", other)).isEqualTo(404);
        assertThat(send(post(RPC + "/" + r.getEnrollmentId() + "/slot").contentType("application/json").content("{\"slotId\":1}"), other).getStatus()).isEqualTo(404);
        assertThat(rpcs.findById(r.getId()).orElseThrow().getBatchSlot()).isNotNull();
    }

    @Test
    void anRpcCourseCanHaveItsOwnInitialAmount() throws Exception {
        CoursesEntity small = course("Small Class ", 30090);
        small.setCourseCategory("RPC");
        courses.save(small);
        RpcEnroll r = rpc(2000);
        String url = RPC + "/" + r.getEnrollmentId(), id = small.getId().toString(), slot = agri.getId().toString();
        order(url, "option", "INITIAL", "courseId", id);
        assertThat(lastPaise).as("not set: the RPTO's").isEqualTo(2000_00);
        order(url, "option", "INITIAL", "courseId", id, "addOnSlotId", slot);
        assertThat(lastPaise).as("an add-on without its own amount is paid in full").isEqualTo(12000_00);
        initial(small, 3000);
        initial(agri.getCourse(), 1500);
        order(url, "option", "INITIAL", "courseId", mapping.getCourse().getId().toString());
        assertThat(lastPaise).as("not an RPC course").isEqualTo(2000_00);
        String both = order(url, "option", "INITIAL", "courseId", id, "addOnSlotId", slot);
        assertThat(lastPaise).isEqualTo(4500_00);
        assertThat(pay(RPC, r.getEnrollmentId(), both).getInt("balance")).isEqualTo(37000);
        assertThat(mine(agri).balance()).isEqualByComparingTo("8500");
    }
}
