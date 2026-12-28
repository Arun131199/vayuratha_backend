package com.vayurathaEcom.vayuecom.security;

import com.sun.net.httpserver.HttpServer;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.serviceImpl.ExpoPushServiceImpl;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** "V-One" for orders and bookings, a ting for the rest, and the default sound for older apps. */
class PushSoundTest extends SecurityTestBase {

    @Autowired ExpoPushServiceImpl push;
    @Autowired com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository pilots;
    private final BlockingQueue<String> sent = new LinkedBlockingQueue<>();
    private HttpServer expo;
    private Object realUrl;

    @BeforeEach
    void fakeExpo() throws Exception {
        expo = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        expo.createContext("/send", ex -> {
            sent.add(new String(ex.getRequestBody().readAllBytes()));
            byte[] ok = "{\"data\":{\"status\":\"ok\"}}".getBytes();
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, ok.length);
            ex.getResponseBody().write(ok);
            ex.close();
        });
        expo.start();
        realUrl = ReflectionTestUtils.getField(push, "baseUrl");
        ReflectionTestUtils.setField(push, "baseUrl", "http://127.0.0.1:" + expo.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        ReflectionTestUtils.setField(push, "baseUrl", realUrl);
        expo.stop(0);
    }

    private void register(User user, String token, String extra) throws Exception {
        int status = mvc.perform(patch("/api/auth/push-token").header("Authorization", "Bearer " + tokenFor(user))
                .contentType("application/json").content("{\"token\":\"" + token + "\"" + extra + "}"))
                .andReturn().getResponse().getStatus();
        assertEquals(200, status);
    }

    private void expect(String token, String type, String channel, String sound) throws Exception {
        push.sendPushNotification(token, "Hi", "Body", Map.of("type", type));
        String raw = sent.poll(5, TimeUnit.SECONDS);
        assertNotNull(raw, "nothing sent for " + type);
        JSONObject p = new JSONObject(raw);
        assertEquals(channel, p.getString("channelId"), type);
        assertEquals(sound, p.getString("sound"), type);
    }

    @Test
    void soundDependsOnTypeAndAppVersion() throws Exception {
        User user = customer("sound");
        String token = "ExponentPushToken[" + unique().replaceAll("[^A-Za-z0-9]", "") + "]";

        register(user, token, "");
        expect(token, "ORDER", "default", "default");

        register(user, token, ",\"sounds\":true");
        for (String type : new String[]{"ORDER", "ORDER_STATUS", "BOOKING_UPDATE", "APPOINTMENT_STATUS", "COURSE_STATUS"}) {
            expect(token, type, "vone_booking_v1", "v_one_female.wav");
        }
        for (String type : new String[]{"ENGAGEMENT", "PROMO_OFFER", "REVIEW_REPLY"}) {
            expect(token, type, "vone_general_v1", "vone_ting.wav");
        }

        // back on an older app, and phones we don't know
        register(user, token, "");
        expect(token, "ORDER", "default", "default");
        expect("ExponentPushToken[unknownphone]", "NEW_JOB", "default", "default");
    }

    @Test
    void pilotsKeepThePhonesOwnSound() throws Exception {
        String mobile = "9" + String.valueOf(System.nanoTime()).substring(0, 9);
        var pilot = pilots.save(com.vayurathaEcom.vayuecom.enitity.pilot.Pilot.builder().mobile(mobile).fullName("Pilot").city("Salem").build());
        String token = "ExponentPushToken[" + unique().replaceAll("[^A-Za-z0-9]", "") + "p]";
        registerPilot(jwt.generatePilotToken(mobile, pilot.getId()), token, "");
        expect(token, "NEW_JOB", "default", "default");
        expect(token, "JOB_REMINDER", "default", "default");
    }

    private void registerPilot(String login, String token, String extra) throws Exception {
        assertEquals(200, mvc.perform(put("/api/v1/pilots/me/push-token").header("Authorization", "Bearer " + login)
                .contentType("application/json").content("{\"token\":\"" + token + "\"" + extra + "}"))
                .andReturn().getResponse().getStatus());
    }
}
