package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.service.jobs.GcsResumeStorageService;
import com.vayurathaEcom.vayuecom.serviceImpl.NotificationBroadcastService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** After its last date a job is shown as finished and takes no applications, until an admin extends the date. */
class JobLastDateTest extends SecurityTestBase {

    @MockitoBean NotificationBroadcastService broadcast;
    @MockitoBean GcsResumeStorageService resumes; // no real file storage in tests

    private String admin;

    private static String body(LocalDate lastDate) throws Exception {
        return new JSONObject().put("title", "Drone Pilot").put("location", "Salem").put("description", "Fly")
                .put("applicationDeadline", lastDate.toString()).toString();
    }

    private void setLastDate(long id, LocalDate date) throws Exception {
        assertEquals(200, mvc.perform(put("/api/admin/jobs/" + id).header("Authorization", "Bearer " + admin)
                .contentType("application/json").content(body(date))).andReturn().getResponse().getStatus());
    }

    private JSONObject find(String url, long id) throws Exception {
        JSONArray list = new JSONObject(mvc.perform(get(url).header("Authorization", "Bearer " + admin))
                .andReturn().getResponse().getContentAsString()).getJSONArray("data");
        for (int i = 0; i < list.length(); i++) {
            if (list.getJSONObject(i).getLong("id") == id) return list.getJSONObject(i);
        }
        return null;
    }

    private int apply(long id, String token) throws Exception {
        return mvc.perform(multipart("/api/jobs/" + id + "/apply")
                .file(new MockMultipartFile("resume", "cv.pdf", "application/pdf", "%PDF-1.4 test".getBytes()))
                .param("name", "Candidate").param("email", "lastdate@test.local").param("mobileNumber", "9000000000")
                .param("gender", "MALE").header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus();
    }

    @Test
    void finishedAfterTheLastDateAndOpenAgainWhenExtended() throws Exception {
        admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        var created = mvc.perform(post("/api/admin/jobs").header("Authorization", "Bearer " + admin)
                .contentType("application/json").content(body(today))).andReturn().getResponse();
        long id = new JSONObject(created.getContentAsString()).getJSONObject("data").getLong("id");

        assertFalse(find("/api/jobs", id).getBoolean("finished"), "the last date itself still takes applications");
        assertNotNull(find("/api/jobs/public", id));

        setLastDate(id, today.minusDays(1));
        assertTrue(find("/api/jobs", id).getBoolean("finished"));
        assertTrue(find("/api/admin/jobs", id).getBoolean("finished"));
        assertNull(find("/api/jobs/public", id));
        String customer = tokenFor(customer("lastdate"));
        assertEquals(400, apply(id, customer));

        setLastDate(id, today.plusDays(3));
        assertFalse(find("/api/jobs", id).getBoolean("finished"));
        assertNotNull(find("/api/jobs/public", id));
        assertEquals(201, apply(id, customer));
    }
}
