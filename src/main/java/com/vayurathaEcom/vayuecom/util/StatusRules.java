package com.vayurathaEcom.vayuecom.util;

import com.vayurathaEcom.vayuecom.enums.*;
import com.vayurathaEcom.vayuecom.enums.repair.RepairStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Set;

/**
 * Finished work stays finished: staff can't move a delivered order or a completed booking back by mistake.
 * Each map lists the final statuses and what may still follow them. A status that is not in the map can change freely.
 * The dashboard has the same list in utils/statusRules.ts.
 */
public final class StatusRules {

    private StatusRules() {}

    public static final Map<OrderStatus, Set<OrderStatus>> ORDER = Map.of(
            OrderStatus.DELIVERED, Set.of(OrderStatus.RETURNED, OrderStatus.REFUNDED),
            OrderStatus.RETURNED, Set.of(OrderStatus.REFUNDED),
            OrderStatus.CANCELLED, Set.of(OrderStatus.REFUNDED),
            OrderStatus.REFUNDED, Set.of());

    public static final Map<EnrollmentStatus, Set<EnrollmentStatus>> ENROLLMENT = Map.of(
            EnrollmentStatus.COMPLETED, Set.of(),
            EnrollmentStatus.CANCELLED, Set.of(),
            EnrollmentStatus.DROPPED, Set.of(),
            // The student can send better documents
            EnrollmentStatus.REJECTED, Set.of(EnrollmentStatus.UNDER_REVIEW));

    public static final Map<AppointmentStatus, Set<AppointmentStatus>> APPOINTMENT = Map.of(
            AppointmentStatus.COMPLETED, Set.of(), AppointmentStatus.CANCELLED, Set.of());

    public static final Map<ReplacementStatus, Set<ReplacementStatus>> REPLACEMENT = Map.of(
            ReplacementStatus.COMPLETED, Set.of(), ReplacementStatus.REJECTED, Set.of());

    public static final Map<RepairStatus, Set<RepairStatus>> REPAIR = Map.of(
            RepairStatus.COMPLETED, Set.of(), RepairStatus.CANCELLED, Set.of());

    /** Same status again is fine (to add a note). */
    public static <E extends Enum<E>> void check(Map<E, Set<E>> rules, E now, E next) {
        if (now == null || now == next || !rules.containsKey(now) || rules.get(now).contains(next)) return;
        throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This is already " + words(now) + ", so it can't be changed to " + words(next));
    }

    private static String words(Enum<?> status) {
        return status == null ? "nothing" : status.name().toLowerCase().replace('_', ' ');
    }
}
