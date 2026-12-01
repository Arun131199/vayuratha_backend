package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationBroadcastService {

    private final NotificationUserRepository users;
    private final ExpoPushServiceImpl expoPushService;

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