package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.MobileTest;
import com.vayurathaEcom.vayuecom.enitity.MobileTestQuestion;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestQuestionRepository;
import com.vayurathaEcom.vayuecom.repository.mobiletest.MobileTestRepository;
import com.vayurathaEcom.vayuecom.service.jobs.GcsResumeStorageService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Apply -> mail -> online interview -> test in the app -> in-person interview, decided in the dashboard. */
class JobHiringTest extends SecurityTestBase {

    @Autowired MobileTestRepository tests;
    @Autowired MobileTestQuestionRepository questions;
    @MockitoBean GcsResumeStorageService resumes; // no real file storage in tests

    private JSONObject send(AbstractMockHttpServletRequestBuilder<?> r, String token) throws Exception {
        if (token != null) r.header("Authorization", "Bearer " + token);
        var res = mvc.perform(r).andReturn().getResponse();
        res.setCharacterEncoding("UTF-8");
        String body = res.getContentAsString();
        JSONObject json = body.startsWith("{") ? new JSONObject(body) : new JSONObject();
        return json.put("_status", res.getStatus());
    }

    private JSONObject json(HttpMethod m, String url, String token, String body) throws Exception {
        var r = request(m, url);
        if (body != null) r.contentType("application/json").content(body);
        return send(r, token);
    }

    private JSONObject myApplication(String token, long id) throws Exception {
        JSONArray list = json(HttpMethod.GET, "/api/jobs/my-applications", token, null).getJSONArray("data");
        for (int i = 0; i < list.length(); i++) if (list.getJSONObject(i).getLong("id") == id) return list.getJSONObject(i);
        fail("application not in my list");
        return null;
    }

    @Test
    void fullHiringFlow() throws Exception {
        String admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));

        // a job test with 3 questions, 2 served
        MobileTest test = tests.save(MobileTest.builder().title("Drone pilot aptitude " + unique()).category("Jobs")
                .questionCount(2).durationMinutes(10).status(MobileTest.ExamStatus.DRAFT).createdAt(Instant.now())
                .isDefaultForNewUsers(false).isArchived(false).jobTest(true).build());
        for (int i = 0; i < 3; i++) {
            questions.save(MobileTestQuestion.builder().test(test).question("Q" + i).optionA("a").optionB("b")
                    .optionC("c").optionD("d").correctAnswer("A").build());
        }
        JSONArray options = json(HttpMethod.GET, "/api/admin/jobs/tests", admin, null).getJSONArray("data");
        assertTrue(options.toString().contains("\"id\":" + test.getId()), "job test is offered in the job form");

        JSONObject job = json(HttpMethod.POST, "/api/admin/jobs", admin, new JSONObject()
                .put("title", "Drone Pilot").put("location", "Salem").put("description", "Fly drones")
                .put("jobTestId", test.getId()).toString());
        assertTrue(job.getInt("_status") == 200 || job.getInt("_status") == 201, job.toString());
        long jobId = job.getJSONObject("data").getLong("id");
        String testUrl = "/api/admin/jobs/" + jobId + "/test";
        assertTrue(json(HttpMethod.PATCH, testUrl, admin, "{\"testId\":null}").getJSONObject("data").isNull("jobTestId"));
        assertEquals(400, json(HttpMethod.PATCH, testUrl, admin, "{\"testId\":-1}").getInt("_status"));
        assertEquals(403, json(HttpMethod.PATCH, testUrl, staffToken("reader", EnumSet.of(Permission.JOB_READ)), "{\"testId\":null}").getInt("_status"));
        assertEquals(test.getId(), json(HttpMethod.PATCH, testUrl, admin, "{\"testId\":" + test.getId() + "}").getJSONObject("data").getLong("jobTestId"));
        assertEquals(test.getId(), job.getJSONObject("data").getLong("jobTestId"));

        // apply
        User me = customer("candidate");
        String token = tokenFor(me);
        var apply = multipart("/api/jobs/" + jobId + "/apply")
                .file(new MockMultipartFile("resume", "cv.pdf", "application/pdf", "%PDF-1.4 test".getBytes()));
        apply.param("name", "Candidate").param("email", "candidate@test.local").param("mobileNumber", "9000000000")
                .param("gender", "MALE");
        JSONObject applied = send(apply, token);
        assertEquals(201, applied.getInt("_status"), applied.toString());
        long appId = applied.getJSONObject("data").getLong("id");
        Mockito.verify(mail, Mockito.timeout(2000)).sendEmail(Mockito.eq("candidate@test.local"),
                Mockito.contains("Application received"), Mockito.anyString());

        JSONObject mine = myApplication(token, appId);
        assertEquals(1, mine.getInt("currentStep"));
        assertFalse(mine.getBoolean("testAvailable"));

        // steps go in order
        assertEquals(409, json(HttpMethod.POST, "/api/jobs/applications/" + appId + "/test/start", token, null).getInt("_status"));
        assertEquals(409, json(HttpMethod.PATCH, "/api/admin/jobs/applications/" + appId + "/stage", admin,
                "{\"stage\":\"TEST\",\"result\":\"PASSED\"}").getInt("_status"));

        JSONObject afterOnline = json(HttpMethod.PATCH, "/api/admin/jobs/applications/" + appId + "/stage", admin,
                "{\"stage\":\"ONLINE_INTERVIEW\",\"result\":\"PASSED\"}");
        assertEquals("SHORTLISTED", afterOnline.getJSONObject("data").getString("status"));

        assertEquals(409, json(HttpMethod.POST, "/api/admin/jobs/applications/" + appId + "/interview-mail", admin,
                new JSONObject().put("templateType", "SELECTED").put("interviewDate", "2027-01-05")
                        .put("interviewTime", "10:00 AM").toString()).getInt("_status"), "not before all 3 steps");

        mine = myApplication(token, appId);
        assertEquals(2, mine.getInt("currentStep"));
        assertTrue(mine.getBoolean("testAvailable"));

        // someone else can't take this candidate's test
        String other = tokenFor(customer("other"));
        assertEquals(404, json(HttpMethod.POST, "/api/jobs/applications/" + appId + "/test/start", other, null).getInt("_status"));

        JSONObject started = json(HttpMethod.POST, "/api/jobs/applications/" + appId + "/test/start", token, null);
        assertEquals(200, started.getInt("_status"), started.toString());
        JSONArray served = started.getJSONObject("data").getJSONArray("questions");
        assertEquals(2, served.length());
        assertFalse(served.getJSONObject(0).has("correctAnswer"), "answers are never sent to the phone");

        // one right, one wrong
        String answers = new JSONObject().put("answers", new JSONArray()
                .put(new JSONObject().put("questionId", served.getJSONObject(0).getLong("id")).put("selected", "A"))
                .put(new JSONObject().put("questionId", served.getJSONObject(1).getLong("id")).put("selected", "B"))).toString();
        assertEquals(200, json(HttpMethod.POST, "/api/jobs/applications/" + appId + "/test/submit", token, answers).getInt("_status"));
        assertEquals(409, json(HttpMethod.POST, "/api/jobs/applications/" + appId + "/test/start", token, null).getInt("_status"),
                "only one try");

        JSONArray forAdmin = json(HttpMethod.GET, "/api/admin/jobs/" + jobId + "/applications", admin, null).getJSONArray("data");
        JSONObject row = forAdmin.getJSONObject(0);
        assertEquals("SUBMITTED", row.getString("testStatus"));
        assertEquals(1, row.getInt("testScore"));
        assertEquals(2, row.getInt("testTotal"));

        json(HttpMethod.PATCH, "/api/admin/jobs/applications/" + appId + "/stage", admin, "{\"stage\":\"TEST\",\"result\":\"PASSED\"}");
        assertEquals(3, myApplication(token, appId).getInt("currentStep"));
        JSONObject hired = json(HttpMethod.PATCH, "/api/admin/jobs/applications/" + appId + "/stage", admin,
                "{\"stage\":\"IN_PERSON\",\"result\":\"PASSED\"}");
        assertEquals("HIRED", hired.getJSONObject("data").getString("status"));
        assertEquals(4, myApplication(token, appId).getInt("currentStep"));

        // selection mail from the dashboard: only now allowed, and the status stays HIRED
        String selectionMail = new JSONObject().put("templateType", "SELECTED").put("interviewDate", "2027-01-05")
                .put("interviewTime", "10:00 AM").put("interviewMode", "Salem office").toString();
        JSONObject selected = json(HttpMethod.POST, "/api/admin/jobs/applications/" + appId + "/interview-mail", admin, selectionMail);
        assertEquals(200, selected.getInt("_status"), selected.toString());
        assertEquals("HIRED", selected.getJSONObject("data").getString("status"));
        assertFalse(selected.getJSONObject("data").isNull("selectionMailSentAt"));
        Mockito.verify(mail, Mockito.timeout(2000)).sendEmail(Mockito.eq("candidate@test.local"),
                Mockito.contains("You are selected"), Mockito.contains("Salem office"));
        // an interview mail can't pull a hired applicant back to shortlisted
        assertEquals(409, json(HttpMethod.POST, "/api/admin/jobs/applications/" + appId + "/interview-mail", admin,
                new JSONObject(selectionMail).put("templateType", "HR_INTERVIEW").toString()).getInt("_status"));

        // a fail rejects
        JSONObject failed = json(HttpMethod.PATCH, "/api/admin/jobs/applications/" + appId + "/stage", admin,
                "{\"stage\":\"IN_PERSON\",\"result\":\"FAILED\"}");
        assertEquals("REJECTED", failed.getJSONObject("data").getString("status"));
        assertEquals(0, myApplication(token, appId).getInt("currentStep"));
    }

    @Test
    void jobTestIsNeverThePaidAppTest() throws Exception {
        String admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
        JSONObject made = json(HttpMethod.POST, "/api/admin/mobile-tests", admin, new JSONObject()
                .put("title", "Job only " + unique()).put("category", "Jobs").put("questionCount", 1)
                .put("durationMinutes", 5).put("jobTest", true).put("isDefaultForNewUsers", true).toString());
        assertTrue(made.getInt("_status") < 300, made.toString());
        JSONObject data = made.getJSONObject("data");
        assertTrue(data.getBoolean("jobTest"));
        assertFalse(data.getBoolean("isDefaultForNewUsers"), "a job test is not offered as the paid test");
    }

    @Test
    void aFreeJobTestCanGoLiveButThePaidTestNeedsAPrice() throws Exception {
        String admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
        assertEquals(200, goLive(admin, true).getInt("_status"));
        JSONObject paid = goLive(admin, false);
        assertEquals(400, paid.getInt("_status"));
        assertTrue(paid.getString("message").contains("price"), paid.toString());
    }

    private JSONObject goLive(String admin, boolean jobTest) throws Exception {
        long id = json(HttpMethod.POST, "/api/admin/mobile-tests", admin, new JSONObject()
                .put("title", "Free " + unique()).put("category", "Jobs").put("questionCount", 1).put("durationMinutes", 5)
                .put("price", 0).put("jobTest", jobTest).toString()).getJSONObject("data").getLong("id");
        questions.save(MobileTestQuestion.builder().test(tests.findById(id).orElseThrow()).question("Q").optionA("a").optionB("b")
                .optionC("c").optionD("d").correctAnswer("A").build());
        return json(HttpMethod.PATCH, "/api/admin/mobile-tests/" + id + "/status", admin, "{\"status\":\"LIVE\"}");
    }
}
