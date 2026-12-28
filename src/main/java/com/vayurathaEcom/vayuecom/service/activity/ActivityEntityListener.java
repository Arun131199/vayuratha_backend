package com.vayurathaEcom.vayuecom.service.activity;

import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.*;
import org.hibernate.persister.entity.EntityPersister;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.temporal.Temporal;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Collects old and new values while a staff request saves records. Personal and secret values are never written, only the field name. */
@Slf4j
@Component
@RequiredArgsConstructor
class ActivityEntityListener implements PostUpdateEventListener, PostInsertEventListener, PostDeleteEventListener {

    /** Side effects of a change, not the change itself */
    private static final Set<String> SKIP = Set.of("ActivityLog", "NotificationLog", "PendingReminder", "OrderTracking", "RefreshToken",
            "CompanyLoginSession", "CompanyTrustedDevice", "UserOtp", "PilotOtp", "UserDevice", "PilotJobDecline", "OrderItem", "ReviewMedia");
    private static final List<String> NAMES = List.of("orderId", "serviceEnrollmentId", "replacementId", "enrollmentId", "bookingCode",
            "productName", "serviceName", "courseName", "categoryName", "packageName", "title", "code", "fullName", "name", "username", "question");
    private static final Pattern IGNORED = Pattern.compile("(?i)^(id|updatedAt|createdAt|version|.*(UpdatedAt|UpdatedOn))$");
    private static final Pattern HIDDEN = Pattern.compile("(?i).*(password|token|otp|secret|hash|signature|pan$|ifsc|upi|account|email|mobile|phone|address|aadhaar|passport|birth|lat$|lng$).*");
    private static final Pattern SHOWN = Pattern.compile("(?i).*(status|price|amount|fee|stock|active|archived|visible|featured|date|slot|time|percent|discount|quantity|limit|result|rating|enabled|courier|tracking|name|title|build|online|payout|count|minutes|category|level|radius).*");

    private final EntityManagerFactory factory;

    @PostConstruct
    void register() {
        EventListenerRegistry registry = factory.unwrap(SessionFactoryImplementor.class).getServiceRegistry().requireService(EventListenerRegistry.class);
        registry.appendListeners(EventType.POST_UPDATE, this);
        registry.appendListeners(EventType.POST_INSERT, this);
        registry.appendListeners(EventType.POST_DELETE, this);
    }

    @Override
    public void onPostUpdate(PostUpdateEvent e) {
        if (skip(e.getEntity())) return;
        String[] fields = e.getPersister().getPropertyNames();
        name(fields, e.getState(), e.getId());
        int[] dirty = e.getDirtyProperties();
        if (dirty == null || e.getOldState() == null) return;
        for (int i : dirty) note(fields[i], e.getOldState()[i], e.getState()[i]);
    }

    @Override
    public void onPostInsert(PostInsertEvent e) {
        if (!skip(e.getEntity())) name(e.getPersister().getPropertyNames(), e.getState(), e.getId());
    }

    @Override
    public void onPostDelete(PostDeleteEvent e) {
        if (!skip(e.getEntity())) name(e.getPersister().getPropertyNames(), e.getDeletedState(), e.getId());
    }

    @Override
    public boolean requiresPostCommitHandling(EntityPersister persister) {
        return false;
    }

    private static boolean skip(Object entity) {
        return !ActivityTrail.active() || SKIP.contains(entity.getClass().getSimpleName());
    }

    private static void name(String[] fields, Object[] values, Object id) {
        try {
            for (String wanted : NAMES) {
                for (int i = 0; i < fields.length; i++) {
                    if (fields[i].equals(wanted) && values != null && values[i] instanceof String s && !s.isBlank()) {
                        ActivityTrail.firstTarget(s);
                        return;
                    }
                }
            }
            ActivityTrail.firstTarget("#" + id);
        } catch (RuntimeException ex) {
            log.debug("No name for the activity log: {}", ex.getMessage());
        }
    }

    private static void note(String field, Object from, Object to) {
        if (IGNORED.matcher(field).matches() || same(from, to)) return;
        String label = label(field);
        if (HIDDEN.matcher(field).matches() || !SHOWN.matcher(field).matches() || !simple(from) || !simple(to)) {
            ActivityTrail.add(label + " changed");
        } else {
            ActivityTrail.change(label, text(from), text(to));
        }
    }

    private static boolean same(Object a, Object b) {
        return a instanceof BigDecimal x && b instanceof BigDecimal y ? x.compareTo(y) == 0 : Objects.equals(a, b);
    }

    private static boolean simple(Object v) {
        return v == null || v instanceof String || v instanceof Number || v instanceof Boolean || v instanceof Enum<?> || v instanceof Temporal;
    }

    private static String text(Object v) {
        if (v == null) return null;
        String s = v instanceof BigDecimal d ? d.stripTrailingZeros().toPlainString()
                : v instanceof Boolean b ? (b ? "yes" : "no") : v.toString();
        return s.length() > 80 ? s.substring(0, 80) + "…" : s;
    }

    /** discountPrice → Discount price */
    private static String label(String field) {
        String s = field.replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
