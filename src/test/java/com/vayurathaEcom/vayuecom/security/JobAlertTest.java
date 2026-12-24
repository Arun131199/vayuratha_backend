package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enums.Permission;
import com.vayurathaEcom.vayuecom.serviceImpl.NotificationBroadcastService;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Posting a job tells the app users once; edits, reopening and jobs nobody can apply for do not. */
class JobAlertTest extends SecurityTestBase {

    @MockitoBean NotificationBroadcastService broadcast;

    private String admin;

    private long postJob(LocalDate deadline) throws Exception {
        var res = mvc.perform(post("/api/admin/jobs").header("Authorization", "Bearer " + admin)
                .contentType("application/json").content(body(deadline))).andReturn().getResponse();
        assertEquals(201, res.getStatus(), res.getContentAsString());
        return new JSONObject(res.getContentAsString()).getJSONObject("data").getLong("id");
    }

    private static String body(LocalDate deadline) throws Exception {
        return new JSONObject().put("title", "Drone Pilot").put("location", "Salem").put("salaryRange", "25k")
                .put("description", "Fly").put("applicationDeadline", deadline == null ? null : deadline.toString()).toString();
    }

    private void verifySent(int times) {
        verify(broadcast, times(times)).broadcastOffer(any(), any(), any(), any(), any(), any());
    }

    @Test
    void onlyANewOpenJobIsAnnounced() throws Exception {
        admin = staffToken("ADMIN", EnumSet.allOf(Permission.class));

        long id = postJob(null);
        @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, Object>> data = ArgumentCaptor.forClass(Map.class);
        verify(broadcast).broadcastOffer(eq("New job: Drone Pilot"), contains("Salem"), isNull(), eq("Jobs"),
                data.capture(), any());
        assertEquals(Map.of("type", "JOB_POSTED", "jobId", id), data.getValue());

        for (String status : new String[]{"CLOSED", "OPEN"}) {
            assertEquals(200, mvc.perform(patch("/api/admin/jobs/" + id + "/status").header("Authorization", "Bearer " + admin)
                    .contentType("application/json").content("{\"status\":\"" + status + "\"}")).andReturn().getResponse().getStatus());
        }
        assertEquals(200, mvc.perform(put("/api/admin/jobs/" + id).header("Authorization", "Bearer " + admin)
                .contentType("application/json").content(body(null))).andReturn().getResponse().getStatus());
        verifySent(1);

        postJob(LocalDate.now().minusDays(2));
        verifySent(1);

        when(broadcast.broadcastOffer(any(), any(), any(), any(), any(), any())).thenThrow(new RuntimeException("push down"));
        postJob(null); // still 201
        verifySent(2);
    }
}
