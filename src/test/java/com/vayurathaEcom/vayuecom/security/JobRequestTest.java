package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.service.jobs.GcsResumeStorageService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** A customer asks for a job in the app; staff with the Jobs permission follow up in the dashboard. */
class JobRequestTest extends SecurityTestBase {

    private static final byte[] PDF = "%PDF-1.4 resume".getBytes();

    @MockitoBean GcsResumeStorageService resumes; // no real file storage in tests

    private JSONObject send(AbstractMockHttpServletRequestBuilder<?> r, String token) throws Exception {
        if (token != null) r.header("Authorization", "Bearer " + token);
        var res = mvc.perform(r).andReturn().getResponse();
        String body = res.getContentAsString();
        return (body.startsWith("{") ? new JSONObject(body) : new JSONObject()).put("_status", res.getStatus());
    }

    private JSONObject ask(String token, String job, String email, String mobile, String message, byte[] pdf) throws Exception {
        var r = multipart("/api/jobs/requests");
        if (pdf != null) r.file(new MockMultipartFile("resume", "My resume.pdf", "application/pdf", pdf));
        r.param("jobWanted", job).param("name", " Karthik ").param("email", email).param("mobileNumber", mobile).param("message", message);
        return send(r, token);
    }

    private JSONObject find(JSONArray list, long id) throws Exception {
        for (int i = 0; i < list.length(); i++) if (list.getJSONObject(i).getLong("id") == id) return list.getJSONObject(i);
        return null;
    }

    @Test
    void customerAsksAndStaffFollowsUp() throws Exception {
        Mockito.when(resumes.generateSignedViewUrl(startsWith("resumes/job_requests/"))).thenReturn("https://files.test/r.pdf");
        String customer = tokenFor(customer("Karthik"));
        String reader = staffToken("READER", EnumSet.of(Permission.JOB_READ));
        String editor = staffToken("EDITOR", EnumSet.of(Permission.JOB_READ, Permission.JOB_UPDATE));
        String other = staffToken("OTHER", EnumSet.of(Permission.PRODUCT_READ));

        JSONObject sent = ask(customer, "Drone Pilot", "karthik@test.local", "+91 98765 43210", "Near Salem", PDF);
        assertEquals(201, sent.getInt("_status"), sent.toString());
        long id = sent.getJSONObject("data").getLong("id");
        Mockito.verify(resumes).uploadPdfResume(startsWith("resumes/job_requests/user_"), any());

        JSONObject row = find(send(request(HttpMethod.GET, "/api/admin/jobs/requests"), reader).getJSONArray("data"), id);
        assertNotNull(row);
        assertEquals("Karthik", row.getString("name"));
        assertEquals("NEW", row.getString("status"));
        assertFalse(row.toString().contains("resumes/job_requests"), "the storage path stays on the server");
        assertEquals("https://files.test/r.pdf",
                send(request(HttpMethod.GET, "/api/admin/jobs/requests/" + id + "/resume"), reader).getString("data"));

        String status = "/api/admin/jobs/requests/" + id + "/status";
        assertEquals(403, send(request(HttpMethod.PATCH, status).contentType("application/json").content("{\"status\":\"CLOSED\"}"), reader).getInt("_status"));
        assertEquals("CONTACTED", send(request(HttpMethod.PATCH, status).contentType("application/json").content("{\"status\":\"CONTACTED\"}"), editor)
                .getJSONObject("data").getString("status"));
        assertEquals(400, send(request(HttpMethod.PATCH, status).contentType("application/json").content("{}"), editor).getInt("_status"));

        for (String token : new String[]{customer, other, null}) {
            assertTrue(blocked(call(HttpMethod.GET, "/api/admin/jobs/requests", token)));
            assertTrue(blocked(call(HttpMethod.GET, "/api/admin/jobs/requests/" + id + "/resume", token)));
        }
        assertTrue(blocked(ask(null, "Drone Pilot", "a@b.co", "9876543210", "Hi", PDF).getInt("_status")), "login needed");
        assertTrue(blocked(ask(editor, "Drone Pilot", "a@b.co", "9876543210", "Hi", PDF).getInt("_status")), "customers only");
    }

    @Test
    void badDetailsAndTooManyRequestsAreRefused() throws Exception {
        User user = customer("Priya");
        String token = tokenFor(user);
        assertEquals(400, ask(token, " ", "a@b.co", "9876543210", "Hi", PDF).getInt("_status"));
        assertEquals(400, ask(token, "Editor", "not-an-email", "9876543210", "Hi", PDF).getInt("_status"));
        assertEquals(400, ask(token, "Editor", "a@b.co", "123", "Hi", PDF).getInt("_status"));
        assertEquals(400, ask(token, "Editor", "a@b.co", "9876543210", "x".repeat(2001), PDF).getInt("_status"));
        assertEquals(400, ask(token, "Editor", "a@b.co", "9876543210", "Hi", null).getInt("_status"));
        assertEquals(400, ask(token, "Editor", "a@b.co", "9876543210", "Hi", "<html>".getBytes()).getInt("_status"));
        Mockito.verify(resumes, Mockito.never()).uploadPdfResume(anyString(), any());

        for (int i = 0; i < 3; i++) assertEquals(201, ask(token, "Editor " + i, "a@b.co", "9876543210", "Hi", PDF).getInt("_status"));
        assertEquals(409, ask(token, "Editor 4", "a@b.co", "9876543210", "Hi", PDF).getInt("_status"));
    }
}
