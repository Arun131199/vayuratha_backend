package com.vayurathaEcom.vayuecom.security.integrity;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Checks that a login, OTP or payment request comes from our own app, installed from Google Play, on a real phone.
 * OFF: nothing is checked. LOG: only writes what it would have blocked. ENFORCE: blocks.
 * Go to ENFORCE only when nearly everybody has an app version that sends the token: older versions are blocked.
 */
@Slf4j
@Service
public class PlayIntegrityService {

    public enum Mode { OFF, LOG, ENFORCE }

    public static final String TOKEN = "X-App-Integrity";
    public static final String NONCE = "X-App-Integrity-Nonce";
    public static final String PACKAGE = "X-App-Package";
    public static final String PROBLEM = "X-App-Integrity-Error";
    private static final long MAX_AGE_MS = 5 * 60 * 1000L;

    private final PlayIntegrityDecoder decoder;
    private final Mode mode;
    private final List<String> packages;
    /** Tokens already used, so that one cannot be copied into other requests. */
    private final Map<String, Long> used = new ConcurrentHashMap<>();

    public PlayIntegrityService(
            PlayIntegrityDecoder decoder,
            @Value("${play.integrity.mode:OFF}") String mode,
            @Value("${play.integrity.packages:com.arun1311.vayurathaecom,com.vayuratha.voneOperators}") List<String> packages) {
        this.decoder = decoder;
        this.mode = Mode.valueOf(mode.trim().toUpperCase(Locale.ROOT));
        this.packages = packages.stream().map(String::trim).toList();
        log.info("Play Integrity check: {}", this.mode);
    }

    public void check(HttpServletRequest request) {
        if (mode == Mode.OFF) return;
        String action = request.getMethod() + " " + request.getRequestURI().replaceFirst("^/api", "");
        String token = request.getHeader(TOKEN);
        String nonce = request.getHeader(NONCE);
        String packageName = request.getHeader(PACKAGE);
        String appProblem = request.getHeader(PROBLEM);

        if (mode == Mode.LOG) {
            // Nobody waits for Google while we are only watching
            CompletableFuture.runAsync(() -> {
                String problem = problem(action, token, nonce, packageName, appProblem);
                log.info("Play Integrity {} for {}{}", problem == null ? "OK" : "WOULD BLOCK", action, problem == null ? "" : ": " + problem);
            });
            return;
        }
        String problem = problem(action, token, nonce, packageName, appProblem);
        if (problem == null) return;
        log.warn("Play Integrity blocked {}: {}", action, problem);
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "We could not verify this app. Please install or update it from Google Play and try again");
    }

    /** Why the request is not from our genuine app; null when it is, or when Google could not be asked. */
    String problem(String action, String token, String nonce, String packageName, String appProblem) {
        if (token == null || token.isBlank() || nonce == null || nonce.isBlank()) {
            return "no token" + (appProblem == null ? "" : " (app says " + appProblem.replaceAll("[^A-Za-z0-9_ -]", "") + ")");
        }
        if (!packages.contains(packageName)) return "unknown app";
        // The app puts this text inside the token, so the token fits only this request (Google allows 500 characters)
        String expected = action + "|" + nonce;

        JsonNode verdict;
        try {
            verdict = decoder.decode(packageName, token);
        } catch (PlayIntegrityDecoder.InvalidTokenException e) {
            return "invalid token";
        } catch (IOException e) {
            // Google down, or our limit for the day is used up: customers must still be able to log in and pay
            log.error("Play Integrity could not be checked, request allowed: {}", e.getMessage());
            return null;
        }

        JsonNode details = verdict.path("requestDetails");
        if (!packageName.equals(details.path("requestPackageName").asString(""))) return "token of another app";
        if (!expected.equals(details.path("requestHash").asString(""))) return "token of another request";
        long now = System.currentTimeMillis();
        if (Math.abs(now - details.path("timestampMillis").asLong(0)) > MAX_AGE_MS) return "old token";

        String app = verdict.path("appIntegrity").path("appRecognitionVerdict").asString("");
        if (!"PLAY_RECOGNIZED".equals(app)) return "app is " + (app.isEmpty() ? "unknown" : app);
        boolean realPhone = false;
        for (JsonNode label : verdict.path("deviceIntegrity").path("deviceRecognitionVerdict")) {
            realPhone |= "MEETS_DEVICE_INTEGRITY".equals(label.asString(""));
        }
        if (!realPhone) return "not a genuine phone";

        used.values().removeIf(at -> now - at > 2 * MAX_AGE_MS);
        return used.putIfAbsent(expected, now) == null ? null : "token used twice";
    }
}
