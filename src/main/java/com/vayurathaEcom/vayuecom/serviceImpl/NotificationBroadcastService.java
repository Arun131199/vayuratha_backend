package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.enitity.NotificationLog;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationLogRepository;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationBroadcastService {

    private final NotificationUserRepository users;
    private final ExpoPushServiceImpl expoPushService;
    private final NotificationLogRepository logs;

    private final ExecutorService broadcastExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "push-broadcast");
        t.setDaemon(true);
        return t;
    });

    /**
     * Admin offer to everyone with notifications on. Saves it in the history and sends it in the
     * background. Returns how many users it goes to; 0 means nobody can get it, and nothing is sent.
     */
    public int broadcastOffer(String title, String body, String imageUrl, String targetScreen,
                              Map<String, Object> extraData, String sentBy) {
        List<User> recipients = users.findAllActiveWithPushToken();
        if (recipients.isEmpty()) {
            log.warn("Broadcast '{}' not sent: no user has a push token", title);
            return 0;
        }
        logs.saveAll(recipients.stream().map(user -> {
            NotificationLog entry = new NotificationLog();
            entry.setUserId(user.getId());
            entry.setSegment("BROADCAST");
            entry.setTitle(cut(title, 200));
            entry.setBody(cut(body, 1000));
            entry.setTarget(targetScreen == null || targetScreen.isBlank() || targetScreen.length() > 50 ? null : targetScreen);
            entry.setImageUrl(imageUrl == null || imageUrl.isBlank() || imageUrl.length() > 1000 ? null : imageUrl.trim());
            entry.setSentBy(sentBy);
            return entry;
        }).toList());
        broadcastExecutor.submit(() -> sendToAllActiveUsers(title, body, imageUrl, targetScreen, extraData));
        return recipients.size();
    }

    private static String cut(String value, int max) {
        return value.length() > max ? value.substring(0, max) : value;
    }

    // 1. ALL USERS BROADCAST (Offers, New Course, New Service, Zomato-style Nudge)
    @Async
    public void sendToAllActiveUsers(String title, String body, String targetScreen, Map<String, Object> extraData) {
        sendToAllActiveUsers(title, body, null, targetScreen, extraData);
    }

    @Async
    public void sendToAllActiveUsers(
            String title,
            String body,
            String imageUrl,
            String targetScreen,
            Map<String, Object> extraData
    ) {
        List<User> allUsers = users.findAllActiveWithPushToken();
        log.info("Broadcasting notification '{}' (hasImage={}) to {} users",
                title, imageUrl != null && !imageUrl.isBlank(), allUsers.size());

        Map<String, Object> payload = new HashMap<>();
        if (targetScreen != null && !targetScreen.isBlank()) {
            payload.put("target", targetScreen);
        }
        if (imageUrl != null && !imageUrl.isBlank()) {
            payload.put("imageUrl", imageUrl.trim());
        }
        if (extraData != null && !extraData.isEmpty()) {
            payload.putAll(extraData);
        }

        for (User user : allUsers) {
            try {
                expoPushService.sendPushNotification(user.getPushToken(), title, body, imageUrl, payload);
            } catch (Exception e) {
                log.warn("Failed push for user {}: {}", user.getId(), e.getMessage());
            }
        }
    }

    // 2. SINGLE USER NOTIFICATION (Order / Service / Course Booking Updates)
    @Async
    public void sendToUser(Long userId, String title, String body, String targetScreen, Map<String, Object> extraData) {
        sendToUser(userId, title, body, null, targetScreen, extraData);
    }

    @Async
    public void sendToUser(
            Long userId,
            String title,
            String body,
            String imageUrl,
            String targetScreen,
            Map<String, Object> extraData
    ) {
        if (userId == null) return;
        users.findById(userId).ifPresent(user -> {
            if (user.getPushToken() == null || user.getPushToken().isBlank()) return;

            Map<String, Object> payload = new HashMap<>();
            if (targetScreen != null && !targetScreen.isBlank()) {
                payload.put("target", targetScreen);
            }
            if (imageUrl != null && !imageUrl.isBlank()) {
                payload.put("imageUrl", imageUrl.trim());
            }
            if (extraData != null && !extraData.isEmpty()) {
                payload.putAll(extraData);
            }

            expoPushService.sendPushNotification(user.getPushToken(), title, body, imageUrl, payload);
        });
    }
}