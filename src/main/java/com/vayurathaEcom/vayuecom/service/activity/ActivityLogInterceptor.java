package com.vayurathaEcom.vayuecom.service.activity;

import com.vayurathaEcom.vayuecom.enitity.ActivityLog;
import com.vayurathaEcom.vayuecom.repository.ActivityLogRepository;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.security.AccessGuard;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Writes one line to the activity log for every change staff make in the dashboard. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActivityLogInterceptor implements HandlerInterceptor {

    static final String FAILED = "activityLog.failed";

    /** POSTs that only read, and things staff do not "change" */
    private static final Pattern NOT_A_CHANGE = Pattern.compile(
            ".*/(search|verify|check|validate|preview|calculate|sync|seen|read|read-all|login|logout|refresh|push-token|heartbeat|send-otp|verify-otp)(/.*)?$|/api/otp/.*|/api/v1/engagement/.*");

    /** First match wins, so the longer names come first */
    private static final Map<String, String> MODULES = new LinkedHashMap<>();
    static {
        String[][] all = {{"/app-promos", "Ads"}, {"/meta/config", "Meta configuration"}, {"/meta/", "Meta leads"}, {"payout", "Pilot payouts"}, {"/service-enrollments", "Service bookings"}, {"pilot", "Pilots"}, {"/replacements", "Replacements"},
                {"/orders", "Orders"}, {"product-categor", "Product categories"}, {"review", "Reviews"}, {"/products", "Products"},
                {"/courses/enrollments", "Course enrollments"}, {"course-enrollments", "Course enrollments"}, {"course", "Courses"},
                {"rpc", "RPC"}, {"rpto", "RPC"}, {"coupon", "Coupons"}, {"app-versions", "App update"}, {"notification", "Push notifications"},
                {"event", "Events"}, {"mobile-tests", "Tests"}, {"job", "Jobs"}, {"repair", "Repairs"}, {"business", "Business enquiries"},
                {"/roles", "Roles"}, {"mobile-users", "Customers"}, {"/admin/users", "Staff"}, {"/auth/", "Own account"}, {"testimonial", "Testimonials"},
                {"student", "Students"}, {"project", "Projects"}, {"service", "Services"}, {"package", "Services"}, {"task", "Tasks"},
                {"lead", "Leads"}, {"appointment", "Appointments"}, {"archive", "Archive"}, {"batch", "Batches"}};
        for (String[] m : all) MODULES.put(m[0], m[1]);
    }

    /** By the last word of the address */
    private static final Map<String, String> ACTIONS = Map.ofEntries(
            Map.entry("export", "Exported a list"), Map.entry("import", "Imported a file"), Map.entry("archive", "Archived"),
            Map.entry("restore", "Restored"), Map.entry("permanent", "Deleted for good"), Map.entry("status", "Changed status"),
            Map.entry("stock", "Changed stock"), Map.entry("refund-retry", "Retried a refund"), Map.entry("send", "Sent"),
            Map.entry("broadcast", "Sent to everyone"), Map.entry("run", "Started a run"), Map.entry("cancel", "Cancelled"),
            Map.entry("pilot", "Assigned a pilot"), Map.entry("reply", "Replied"), Map.entry("reorder", "Changed the order of the list"),
            Map.entry("kyc", "Checked documents"), Map.entry("stage", "Decided a hiring step"), Map.entry("shipment", "Updated shipping"),
            Map.entry("change-password", "Changed own password"), Map.entry("two-factor", "Changed two-step login"),
            Map.entry("interview-mail", "Sent an interview mail"), Map.entry("email", "Sent an email"));

    private final ActivityLogRepository logs;
    private final CompanyUserRepository staff;
    private final AccessGuard guard;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String method = request.getMethod();
        boolean writes = "POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method) || "DELETE".equals(method);
        if (writes && guard.isStaff() && !NOT_A_CHANGE.matcher(request.getRequestURI()).matches()) ActivityTrail.start();
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        ActivityTrail trail = ActivityTrail.finish();
        if (trail == null || ex != null || response.getStatus() >= 400 || request.getAttribute(FAILED) != null) return;
        try {
            var user = staff.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName()).orElse(null);
            String path = pattern(request);
            logs.save(ActivityLog.builder().createdAt(LocalDateTime.now())
                    .staffId(user == null ? null : user.getId()).staffName(user == null ? "Unknown" : cut(user.getName(), 150))
                    .module(module(path)).action(action(request.getMethod(), path))
                    .target(cut(trail.target() == null ? idInPath(request) : trail.target(), 200))
                    .details(cut(trail.details(), 2000)).build());
        } catch (Exception e) {
            log.warn("Activity log not written for {} {}: {}", request.getMethod(), request.getRequestURI(), e.getMessage());
        }
    }

    private static String pattern(HttpServletRequest request) {
        Object p = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        return p == null ? request.getRequestURI() : p.toString();
    }

    static String module(String path) {
        return MODULES.entrySet().stream().filter(m -> path.contains(m.getKey())).map(Map.Entry::getValue).findFirst().orElse("Other");
    }

    static String action(String method, String path) {
        String known = "DELETE".equals(method) && !path.endsWith("/permanent") ? null : ACTIONS.get(path.substring(path.lastIndexOf('/') + 1));
        return known != null ? known : switch (method) {
            case "POST" -> "Added";
            case "DELETE" -> "Deleted";
            default -> "Edited";
        };
    }

    private static String idInPath(HttpServletRequest request) {
        return request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> vars && !vars.isEmpty()
                ? "#" + vars.values().iterator().next() : null;
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
