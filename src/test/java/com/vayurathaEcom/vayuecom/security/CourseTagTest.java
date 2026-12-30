package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enums.Permission;
import org.json.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.*;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** "DGCA Approved" and "300+ candidates" on a course, and the company address, all set by staff. */
class CourseTagTest extends SecurityTestBase {

    private static final String ADDRESS = "/api/v1/admin/company-address";
    @Autowired JdbcTemplate jdbc;

    private MockHttpServletResponse save(HttpMethod method, String url, String staff, JSONObject course) throws Exception {
        var r = multipart(method, url).file(new MockMultipartFile("courseImage", "a.png", "image/png", new byte[]{1}))
                .part(new MockPart("data", course.toString().getBytes()));
        r.header("Authorization", "Bearer " + staff);
        return mvc.perform(r).andReturn().getResponse();
    }

    @Test
    void staffSetTheTagsAndGuestsSeeThem() throws Exception {
        org.mockito.Mockito.when(cloudinary.uploadFile(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenReturn("https://img.test/a.png");
        String staff = staffToken("Course", EnumSet.of(Permission.COURSE_WRITE, Permission.COURSE_UPDATE)), n = unique();
        JSONObject c = new JSONObject().put("courseName", "Course " + n).put("courseCode", n).put("courseDescription", "d").put("coursePrice", 100)
                .put("courseCategory", "Pilot").put("courseDuration", "5 Days").put("courseHighlights", new JSONArray(List.of("h")))
                .put("courseLearnContent", new JSONArray(List.of("l")))
                .put("courseSchedule", new JSONArray("[{\"dayNumber\":1,\"day\":\"Day 1\",\"topic\":\"t\",\"content\":[\"c\"]}]"));
        var made = save(HttpMethod.POST, "/api/v1/courses", staff, c.put("tag", " DGCA Approved ").put("candidatesText", "300+ candidates"));
        assertThat(made.getStatus()).as(made.getContentAsString()).isEqualTo(201);
        String url = "/api/v1/courses/" + new JSONObject(made.getContentAsString()).getJSONObject("data").getLong("id");
        assertThat(guest(url)).contains("\"tag\":\"DGCA Approved\"", "\"candidatesText\":\"300+ candidates\"");

        c.remove("tag"); // an older dashboard does not send it
        assertThat(save(HttpMethod.PUT, url, staff, c.put("candidatesText", "")).getStatus()).isEqualTo(200);
        assertThat(guest(url)).contains("\"tag\":\"DGCA Approved\"", "\"candidatesText\":null");
        assertThat(save(HttpMethod.PUT, url, staff, c.put("tag", "x".repeat(31))).getStatus()).isEqualTo(400);
    }

    @Test
    void companyAddress() throws Exception {
        jdbc.update("update ecom.app_config set company_address = null");
        assertThat(guest("/api/v1/app-config")).contains("Thoraipakkam");
        String staff = staffToken("Course", EnumSet.of(Permission.COURSE_UPDATE)), viewer = staffToken("Viewer", EnumSet.of(Permission.COURSE_READ));
        assertThat(put(viewer, "New office")).isEqualTo(403);
        assertThat(put(staff, " ")).isEqualTo(400);
        assertThat(put(staff, "New office\nChennai")).isEqualTo(200);
        assertThat(guest("/api/v1/app-config")).contains("New office\\nChennai").doesNotContain("Thoraipakkam");
        jdbc.update("update ecom.app_config set company_address = null");
    }

    private int put(String token, String address) throws Exception {
        return mvc.perform(request(HttpMethod.PUT, ADDRESS).header("Authorization", "Bearer " + token).contentType("application/json")
                .content(new JSONObject().put("address", address).toString())).andReturn().getResponse().getStatus();
    }

    private String guest(String url) throws Exception {
        return mvc.perform(get(url)).andReturn().getResponse().getContentAsString();
    }
}
