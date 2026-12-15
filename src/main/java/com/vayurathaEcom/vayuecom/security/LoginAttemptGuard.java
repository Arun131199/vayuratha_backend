package com.vayurathaEcom.vayuecom.security;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Stops password guessing: after too many wrong passwords the account must wait. Kept in memory, per server instance. */
@Component
public class LoginAttemptGuard {

    private static final int MAX_FAILURES = 8;
    private static final long WINDOW_MS = 10 * 60 * 1000L;
    private static final int MAX_TRACKED = 10_000;

    private record Attempts(int count, long since) {}

    private final Map<String, Attempts> failures = new ConcurrentHashMap<>();

    public void check(String scope, String email) {
        Attempts a = failures.get(key(scope, email));
        if (a != null && a.count() >= MAX_FAILURES && System.currentTimeMillis() - a.since() < WINDOW_MS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many wrong attempts. Please try again after 10 minutes");
        }
    }

    public void failed(String scope, String email) {
        long now = System.currentTimeMillis();
        if (failures.size() > MAX_TRACKED) {
            failures.values().removeIf(a -> now - a.since() >= WINDOW_MS);
        }
        failures.merge(key(scope, email), new Attempts(1, now), (old, fresh) ->
                now - old.since() >= WINDOW_MS ? fresh : new Attempts(old.count() + 1, now));
    }

    public void succeeded(String scope, String email) {
        failures.remove(key(scope, email));
    }

    private static String key(String scope, String email) {
        return scope + ":" + (email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
    }
}
