package com.vayurathaEcom.vayuecom.service.activity;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * What the current staff request changed. Started and read by ActivityLogInterceptor, filled by ActivityEntityListener.
 * Outside a staff request every call here does nothing.
 */
public final class ActivityTrail {

    private static final int MAX_CHANGES = 20;
    private static final ThreadLocal<ActivityTrail> CURRENT = new ThreadLocal<>();

    private String target;
    private boolean fixedTarget;
    private final Set<String> changes = new LinkedHashSet<>();

    private ActivityTrail() {}

    static void start() {
        CURRENT.set(new ActivityTrail());
    }

    static ActivityTrail finish() {
        ActivityTrail t = CURRENT.get();
        CURRENT.remove();
        return t;
    }

    static boolean active() {
        return CURRENT.get() != null;
    }

    /** For changes made with an update query, which the entity listener does not see. */
    public static void change(String field, Object from, Object to) {
        add(field + ": " + (from == null ? "none" : from) + " → " + (to == null ? "none" : to));
    }

    public static void target(String name) {
        ActivityTrail t = CURRENT.get();
        if (t == null || name == null) return;
        t.target = name;
        t.fixedTarget = true;
    }

    static void add(String text) {
        ActivityTrail t = CURRENT.get();
        if (t != null && t.changes.size() < MAX_CHANGES) t.changes.add(text);
    }

    /** The first record touched is the one the request was about. */
    static void firstTarget(String name) {
        ActivityTrail t = CURRENT.get();
        if (t != null && !t.fixedTarget && t.target == null) t.target = name;
    }

    String target() {
        return target;
    }

    String details() {
        return changes.isEmpty() ? null : String.join("; ", changes);
    }
}
