package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestTemplate;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Sends pushes through Expo. Expo first answers with a ticket ("I took it"), and only later with a
 * receipt that says whether Google / Apple delivered it. Both are checked here, so a missing FCM key
 * or an uninstalled app shows up in the log instead of failing silently.
 */
@Slf4j
@Service
public class ExpoPushServiceImpl implements ExpoPushService {

    private static final int RECEIPT_BATCH = 300;

    /** Orders and bookings say "V-One"; everything else gets the short ting. */
    private static final java.util.Set<String> BOOKING_TYPES = java.util.Set.of(
            "ORDER", "ORDER_STATUS", "BOOKING_UPDATE", "APPOINTMENT_STATUS", "COURSE_STATUS");

    private final RestTemplate restTemplate;

    @Value("${expo.push.access-token:}")
    private String accessToken;

    @Value("${expo.push.base-url:https://exp.host/--/api/v2/push}")
    private String baseUrl;

    /** Expo asks to wait a little before reading receipts. */
    @Value("${expo.push.receipt-delay-seconds:20}")
    private long receiptDelaySeconds;

    @Autowired(required = false)
    private UserRepository userRepository;

    private record PendingTicket(String ticketId, String pushToken, long sentAt) { }

    private final Queue<PendingTicket> pendingTickets = new ConcurrentLinkedQueue<>();
    private ScheduledExecutorService receiptChecker;

    public ExpoPushServiceImpl() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        restTemplate = new RestTemplate(factory);
    }

    @PostConstruct
    void startReceiptChecker() {
        long every = Math.max(1, Math.min(receiptDelaySeconds, 15));
        receiptChecker = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "expo-receipts");
            t.setDaemon(true);
            return t;
        });
        receiptChecker.scheduleWithFixedDelay(this::checkReceipts, every, every, TimeUnit.SECONDS);
    }

    @PreDestroy
    void stopReceiptChecker() {
        if (receiptChecker != null) receiptChecker.shutdownNow();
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

    private HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Accept", "application/json");
        if (accessToken != null && !accessToken.isBlank()) {
            headers.setBearerAuth(accessToken);
        }
        return headers;
    }

    private void sendNow(String pushToken, String title, String body, String imageUrl, Object data) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("to", pushToken);
            payload.put("title", title);
            payload.put("body", body);
            payload.put("priority", "high");
            if (hasVoneSounds(pushToken)) {
                boolean booking = data instanceof Map<?, ?> d && BOOKING_TYPES.contains(String.valueOf(d.get("type")));
                // the channel sets the sound on Android, "sound" sets it on iOS; same names as in the app
                payload.put("channelId", booking ? "vone_booking_v1" : "vone_general_v1");
                payload.put("sound", booking ? "v_one_female.wav" : "vone_ting.wav");
            } else {
                payload.put("channelId", "default");
                payload.put("sound", "default");
            }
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

            Map<?, ?> response = restTemplate.postForObject(
                    baseUrl + "/send",
                    new HttpEntity<>(payload, headers()),
                    Map.class
            );
            Object ticketObject = response == null ? null : response.get("data");
            if (ticketObject instanceof List<?> list && !list.isEmpty()) {
                ticketObject = list.get(0);
            }
            if (!(ticketObject instanceof Map<?, ?> ticket)) {
                log.error("Expo returned no push ticket; check credentials and configuration");
                return;
            }
            if (!"ok".equals(ticket.get("status"))) {
                handleError("Expo rejected push notification", ticket, pushToken);
                return;
            }
            Object id = ticket.get("id");
            if (id != null) {
                pendingTickets.add(new PendingTicket(id.toString(), pushToken, System.currentTimeMillis()));
            }
            log.info("Expo accepted push ticket {}; delivery is checked in about {} s", id, receiptDelaySeconds);
        } catch (Exception error) {
            log.error("Expo push request failed ({}); verify connectivity and credentials",
                    error.getClass().getSimpleName());
        }
    }

    /** Older apps don't have the sound channels and may not show a push sent to them, so they keep "default". */
    private boolean hasVoneSounds(String pushToken) {
        try {
            return userRepository != null && userRepository.existsByPushTokenAndPushSoundsTrue(pushToken);
        } catch (Exception e) {
            log.warn("Could not check the notification sound ({}); using the default", e.getClass().getSimpleName());
            return false;
        }
    }

    /** Reads the receipts of tickets old enough, and logs every message Google / Apple did not deliver. */
    void checkReceipts() {
        try {
            long readyBefore = System.currentTimeMillis() - receiptDelaySeconds * 1000;
            List<PendingTicket> ready = new ArrayList<>();
            for (Iterator<PendingTicket> it = pendingTickets.iterator(); it.hasNext() && ready.size() < RECEIPT_BATCH; ) {
                PendingTicket ticket = it.next();
                if (ticket.sentAt() <= readyBefore) {
                    ready.add(ticket);
                    it.remove();
                }
            }
            if (ready.isEmpty()) return;

            Map<String, String> tokenByTicket = new HashMap<>();
            ready.forEach(t -> tokenByTicket.put(t.ticketId(), t.pushToken()));

            Map<?, ?> response = restTemplate.postForObject(
                    baseUrl + "/getReceipts",
                    new HttpEntity<>(Map.of("ids", new ArrayList<>(tokenByTicket.keySet())), headers()),
                    Map.class
            );
            Object receipts = response == null ? null : response.get("data");
            if (!(receipts instanceof Map<?, ?> byId)) {
                log.warn("Expo returned no push receipts for {} message(s)", ready.size());
                return;
            }
            int delivered = 0;
            for (Map.Entry<?, ?> entry : byId.entrySet()) {
                if (!(entry.getValue() instanceof Map<?, ?> receipt)) continue;
                if ("ok".equals(receipt.get("status"))) {
                    delivered++;
                } else {
                    handleError("Push not delivered", receipt, tokenByTicket.get(String.valueOf(entry.getKey())));
                }
            }
            log.info("Push receipts: {} of {} handed to Google / Apple", delivered, ready.size());
        } catch (Exception error) {
            log.warn("Could not read Expo push receipts ({})", error.getClass().getSimpleName());
        }
    }

    private void handleError(String what, Map<?, ?> result, String pushToken) {
        Object details = result.get("details");
        Object code = details instanceof Map<?, ?> detailMap ? detailMap.get("error") : null;
        String error = code == null ? "unknown" : code.toString();
        // Expo's own words, e.g. "Failed to authenticate with the FCM server" or a SenderId mismatch
        Object message = result.get("message");
        if (message != null && !"DeviceNotRegistered".equals(error)) {
            log.warn("{}: Expo says: {}", what, message);
        }
        switch (error) {
            case "DeviceNotRegistered" -> {
                int cleared = pushToken != null && userRepository != null ? userRepository.clearPushToken(pushToken) : 0;
                log.warn("{}: the app was removed or logged out on that phone; token removed from {} user(s)", what, cleared);
            }
            // Google did not accept this phone's token. If other phones get the same message, the key in Expo is fine.
            case "DeveloperError" -> log.error(
                    "{}: DeveloperError for user id(s) {}. If other phones got this push, this phone has an old app build: "
                            + "install the latest build and open it once while logged in. If every phone fails, check the FCM V1 key in Expo.",
                    what, userIdsOf(pushToken));
            case "InvalidCredentials" -> log.error(
                    "{}: {}. Google refused the FCM key saved in Expo. Upload the FCM V1 service account key in Expo (Credentials > Android).",
                    what, error);
            case "MessageTooBig" -> log.error("{}: the message is too big (over 4 KB)", what);
            case "MessageRateExceeded" -> log.warn("{}: too many messages to one phone; send fewer", what);
            default -> log.error("{}; error code: {}", what, error);
        }
    }

    /** Who a failed push was for, so the log names the phone to fix. The token itself is never logged. */
    private List<Long> userIdsOf(String pushToken) {
        return pushToken != null && userRepository != null ? userRepository.findIdsByPushToken(pushToken) : List.of();
    }
}
