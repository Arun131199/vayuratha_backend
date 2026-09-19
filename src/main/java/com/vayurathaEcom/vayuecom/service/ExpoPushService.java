package com.vayurathaEcom.vayuecom.service;

public interface ExpoPushService {
    void sendPushNotification(String pushToken, String title, String body, Object data);
}