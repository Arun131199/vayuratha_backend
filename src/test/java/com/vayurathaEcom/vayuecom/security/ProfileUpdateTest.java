package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.User;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class ProfileUpdateTest extends SecurityTestBase {

    private MockHttpServletResponse upload(String token, String type, int bytes) throws Exception {
        var req = multipart("/api/auth/profile/photo").file(new MockMultipartFile("photo", "me.jpg", type, new byte[bytes]));
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mvc.perform(req).andReturn().getResponse();
    }

    @Test
    void onlyALoggedInCustomerCanUploadAPhoto() throws Exception {
        when(cloudinary.uploadFile(any(), eq("profiles"))).thenReturn("https://img.test/me.jpg");
        String token = tokenFor(customer("Anu"));
        var ok = upload(token, "image/jpeg", 100);
        assertEquals(200, ok.getStatus(), ok.getContentAsString());
        assertEquals("https://img.test/me.jpg", new JSONObject(ok.getContentAsString()).getString("data"));

        assertEquals(401, upload(null, "image/jpeg", 100).getStatus());
        assertEquals(400, upload(token, "video/mp4", 100).getStatus());
        assertEquals(400, upload(token, "image/jpeg", 0).getStatus());
        assertEquals(400, upload(token, "image/jpeg", 10 * 1024 * 1024 + 1).getStatus());
        verify(cloudinary, times(1)).uploadFile(any(), any());
    }

    private MockHttpServletResponse save(String token, User shown, String image) throws Exception {
        return mvc.perform(put("/api/auth/profile").header("Authorization", "Bearer " + token)
                .contentType("application/json").content(new JSONObject().put("userId", shown.getId()).put("name", shown.getName())
                        .put("email", shown.getEmail()).put("mobile", shown.getMobile()).put("profileImage", image).toString()))
                .andReturn().getResponse();
    }

    @Test
    void newPhotoAloneIsSaved() throws Exception {
        User anu = customer("Anu");
        var res = save(tokenFor(anu), anu, "https://img.test/new.jpg");
        assertEquals(200, res.getStatus(), res.getContentAsString());
        assertEquals("https://img.test/new.jpg", users.findById(anu.getId()).orElseThrow().getProfileImage());
    }

    /** Logged in on the local server, then the app was pointed at live: same id, but another person's account. */
    @Test
    void loginFromAnotherServerCannotTouchSomeoneElsesAccount() throws Exception {
        User anu = customer("Anu"), balu = customer("Balu");
        String foreign = jwt.generateToken(anu.getEmail(), balu.getId());
        assertEquals(401, save(foreign, anu, "https://img.test/x.jpg").getStatus(), "401 makes the app ask for a new login");
        assertNull(users.findById(balu.getId()).orElseThrow().getProfileImage());
    }

    @Test
    void capitalLettersInTheEmailStillWork() throws Exception {
        User anu = customer("Anu");
        String token = jwt.generateToken(anu.getEmail().toUpperCase(), anu.getId());
        assertEquals(200, save(token, anu, "https://img.test/a.jpg").getStatus());
    }
}
