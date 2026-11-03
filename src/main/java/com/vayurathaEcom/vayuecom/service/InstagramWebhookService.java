package com.vayurathaEcom.vayuecom.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.vayurathaEcom.vayuecom.enitity.InstagramWebhookEvent;
import com.vayurathaEcom.vayuecom.repository.InstagramWebhookEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class InstagramWebhookService {

    private static final Logger log = LoggerFactory.getLogger(InstagramWebhookService.class);
    private static final String SIGNATURE_HEADER = "X-Hub-Signature-256";

    private final InstagramWebhookEventRepository repository;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Value("${instagram.webhook.verify-token}")
    private String verifyToken;

    @Value("${instagram.webhook.app-secret:}")
    private String appSecret;

    @Value("${instagram.webhook.odoo-forward-url:}")
    private String odooForwardUrl;

    @Value("${instagram.webhook.max-attempts:10}")
    private int maxAttempts;

    public InstagramWebhookService(InstagramWebhookEventRepository repository) {
        this.repository = repository;
    }

    public boolean isVerifyRequestValid(String mode, String token) {
        return "subscribe".equals(mode) && verifyToken.equals(token);
    }

    public boolean isSignatureValid(String body, String header) {
        if (appSecret.isBlank()) {
            return true;
        }
        if (header == null || !header.startsWith("sha256=")) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = "sha256=" + HexFormat.of().formatHex(
                    mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    header.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            log.error("Signature validation error", e);
            return false;
        }
    }

    /** Stores the event first, then tries to forward it to Odoo. */
    public void handleIncoming(String body, String signature) {
        log.debug("Instagram webhook payload: {}", body);

        InstagramWebhookEvent event = new InstagramWebhookEvent();
        event.setPayload(body);
        event.setSignature(signature);
        event = repository.save(event);

        if (!odooForwardUrl.isBlank()) {
            forward(event);
        }
    }

    @Scheduled(fixedDelayString = "${instagram.webhook.retry-interval-ms:60000}")
    public void retryPending() {
        if (odooForwardUrl.isBlank()) {
            return;
        }
        List<InstagramWebhookEvent> pending = repository
                .findTop50ByStatusInAndAttemptsLessThanOrderByReceivedAtAsc(
                        List.of(InstagramWebhookEvent.Status.RECEIVED, InstagramWebhookEvent.Status.FAILED),
                        maxAttempts);
        for (InstagramWebhookEvent event : pending) {
            forward(event);
        }
    }

    private void forward(InstagramWebhookEvent event) {
        event.setAttempts(event.getAttempts() + 1);
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(odooForwardUrl))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(event.getPayload(), StandardCharsets.UTF_8));
            if (event.getSignature() != null) {
                builder.header(SIGNATURE_HEADER, event.getSignature());
            }

            HttpResponse<String> response = httpClient.send(builder.build(),
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                event.setStatus(InstagramWebhookEvent.Status.FORWARDED);
                event.setForwardedAt(Instant.now());
                event.setLastError(null);
            } else {
                markFailed(event, "Odoo returned status " + response.statusCode());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            markFailed(event, "Interrupted while forwarding");
        } catch (Exception e) {
            markFailed(event, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        repository.save(event);
    }

    private void markFailed(InstagramWebhookEvent event, String error) {
        log.error("Instagram event {} forward failed: {}", event.getId(), error);
        event.setStatus(InstagramWebhookEvent.Status.FAILED);
        event.setLastError(error.length() > 500 ? error.substring(0, 500) : error);
    }
}