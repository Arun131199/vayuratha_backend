package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
public class ExpoPushServiceImpl implements ExpoPushService {

    private static final String EXPO_PUSH_URL =
            "https://exp.host/--/api/v2/push/send";

    private final RestTemplate restTemplate;

    @Value("${expo.push.access-token:}")
    private String accessToken;

    public ExpoPushServiceImpl() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        restTemplate = new RestTemplate(factory);
    }

    @Override
    public void sendPushNotification(String pushToken, String title, String body, Object data) {
        sendPushNotification(pushToken, title, body, null, data);
    }

    public void sendPushNotification(String pushToken, String title, String body, String imageUrl, Object data) {
        if (pushToken == null || pushToken.isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            sendNow(pushToken, title, body, imageUrl, data);
                        }
                    }
            );
        } else {
            sendNow(pushToken, title, body, imageUrl, data);
        }
    }

    private void sendNow(String pushToken, String title, String body, String imageUrl, Object data) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("to", pushToken);
            payload.put("title", title);
            payload.put("body", body);
            payload.put("sound", "default");
            payload.put("priority", "high");
            payload.put("channelId", "default");
            if (data != null) {
                payload.put("data", data);
            }

            // Image shown inside the system notification (Android). iOS needs a Notification Service Extension.
            String image = imageUrl == null ? "" : imageUrl.trim();
            if (!image.isEmpty()) {
                if (image.startsWith("https://")) {
                    payload.put("richContent", Map.of("image", image));
                    payload.put("mutableContent", true);
                } else {
                    log.warn("Push image ignored: the URL must start with https://");
                }
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Accept", "application/json");
            if (accessToken != null && !accessToken.isBlank()) {
                headers.setBearerAuth(accessToken);
            }
            Map<?, ?> response = restTemplate.postForObject(
                    EXPO_PUSH_URL,
                    new HttpEntity<>(payload, headers),
                    Map.class
            );
            Object ticketObject = response == null ? null : response.get("data");
            if (!(ticketObject instanceof Map<?, ?> ticket)) {
                log.error("Expo returned no push ticket; check credentials and configuration");
                return;
            }
            if (!"ok".equals(ticket.get("status"))) {
                Object details = ticket.get("details");
                Object code = details instanceof Map<?, ?> detailMap ? detailMap.get("error") : "unknown";
                log.error("Expo rejected push notification; error code: {}", code);
                return;
            }
            log.info("Expo accepted push ticket {} (device delivery not yet confirmed)", ticket.get("id"));
        } catch (Exception error) {
            log.error("Expo push request failed ({}); verify connectivity and credentials",
                    error.getClass().getSimpleName());
        }
    }
}