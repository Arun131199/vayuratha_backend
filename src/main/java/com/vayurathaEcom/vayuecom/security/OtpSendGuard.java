package com.vayurathaEcom.vayuecom.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetAddress;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sending an OTP needs no login, so anyone could make us call or text a stranger again and again.
 * Limits how many go to one mobile / email, and how many one internet address may ask for.
 */
@Component
public class OtpSendGuard {

    static final int MAX_PER_RECIPIENT = 6;
    /** Many phones of one mobile network share an address, so this one is generous. */
    static final int MAX_PER_ADDRESS = 40;
    private static final long WINDOW_MS = 60 * 60 * 1000L;
    private static final int MAX_TRACKED = 20_000;

    private final Map<String, Deque<Long>> sent = new ConcurrentHashMap<>();

    /** Counts this request, or refuses it with 429. Call before sending. */
    public void acquire(String recipient, HttpServletRequest request) {
        String address = clientAddress(request);
        if (address != null && !add("ip:" + address, MAX_PER_ADDRESS)) throw tooMany();
        if (!add(key(recipient), MAX_PER_RECIPIENT)) throw tooMany();
    }

    /** Nothing was sent after all: do not hold it against this mobile / email. */
    public void release(String recipient) {
        sent.computeIfPresent(key(recipient), (k, times) -> {
            times.pollLast();
            return times.isEmpty() ? null : times;
        });
    }

    private boolean add(String key, int max) {
        long now = System.currentTimeMillis();
        if (sent.size() > MAX_TRACKED) {
            sent.keySet().forEach(k -> sent.computeIfPresent(k, (x, times) -> now - times.getLast() >= WINDOW_MS ? null : times));
        }
        boolean[] allowed = {false};
        sent.compute(key, (k, old) -> {
            Deque<Long> times = old == null ? new ArrayDeque<>() : old;
            while (!times.isEmpty() && now - times.getFirst() >= WINDOW_MS) times.pollFirst();
            if (times.size() < max) {
                times.addLast(now);
                allowed[0] = true;
            }
            return times;
        });
        return allowed[0];
    }

    /**
     * nginx on this server adds the caller's address at the end of X-Forwarded-For; what comes before it is the
     * caller's own claim. Null when only nginx's own address is known: a limit on that would block everybody.
     */
    static String clientAddress(HttpServletRequest request) {
        String direct = request.getRemoteAddr();
        if (!isLocal(direct)) return direct;
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null) return null;
        String last = forwarded.substring(forwarded.lastIndexOf(',') + 1).trim();
        return last.isEmpty() || isLocal(last) ? null : last;
    }

    private static boolean isLocal(String address) {
        if (address == null || !address.matches("[0-9a-fA-F:.]+")) return true; // never looks up a name
        try {
            InetAddress ip = InetAddress.getByName(address);
            return ip.isLoopbackAddress() || ip.isSiteLocalAddress() || ip.isAnyLocalAddress();
        } catch (java.net.UnknownHostException e) {
            return true;
        }
    }

    /** "+91 98765 43210" and "9876543210" are the same phone, whichever app asks. */
    private static String key(String recipient) {
        String r = recipient == null ? "" : recipient.trim().toLowerCase(Locale.ROOT);
        if (r.contains("@")) return "to:" + r;
        String digits = r.replaceAll("\\D", "");
        return "to:" + (digits.length() > 10 ? digits.substring(digits.length() - 10) : digits);
    }

    private static ResponseStatusException tooMany() {
        return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many OTP requests. Please try again after an hour");
    }
}
