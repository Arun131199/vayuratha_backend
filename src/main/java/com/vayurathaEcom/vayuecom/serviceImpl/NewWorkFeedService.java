package com.vayurathaEcom.vayuecom.serviceImpl;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** The dashboard bell: the newest orders, bookings and enquiries, read without loading the full lists. */
@Service
@RequiredArgsConstructor
public class NewWorkFeedService {

    private static final int SIZE = 20;

    private final EntityManager em;
    private final com.vayurathaEcom.vayuecom.security.AccessGuard guard;

    /** key is for example PRODUCT-12, the same as older dashboards used. */
    public record NewWork(String key, String type, String message, Instant at) {}

    @Transactional(readOnly = true)
    public List<NewWork> latest() {
        Set<String> can = DashboardInsightsService.permissions();
        boolean orders = can.contains("ORDER_READ");
        List<NewWork> out = new ArrayList<>();
        if (orders) {
            add(out, "PRODUCT", "New product booking %s from %s", "select e.id, e.orderedAt, e.orderId, e.customerName from Order e where e.orderedAt is not null order by e.orderedAt desc");
            add(out, "APPOINTMENT", "New appointment %s from %s", "select e.id, e.createdAt, e.appointmentId, e.fullName from Appointment e where e.createdAt is not null order by e.createdAt desc");
            add(out, "REPLACEMENT", "New replacement request %s for order %s", "select e.id, e.createdAt, e.replacementId, e.order.orderId from OrderReplacement e where e.createdAt is not null order by e.createdAt desc");
        }
        if (orders || can.contains("SERVICE_ENROLLMENT_READ"))
            add(out, "SERVICE", "New service booking %s from %s", "select e.id, e.createdAt, e.serviceEnrollmentId, e.fullName from ServiceEnrollment e where e.createdAt is not null order by e.createdAt desc");
        if (orders || can.contains("COURSE_ENROLLMENT_READ"))
            add(out, "COURSE", "New course enrollment %s from %s", "select e.id, e.enrolledAt, e.enrollmentId, e.fullName from CourseEnrollment e where e.enrolledAt is not null order by e.enrolledAt desc");
        if (can.contains("RPC_READ"))
            add(out, "RPC", "New RPC enquiry %s from %s", "select e.id, e.createdAt, e.enrollmentId, e.username from RpcEnroll e where e.createdAt is not null order by e.createdAt desc");
        if (can.contains("META_LEAD_READ")) {
            // Staff without "All Leads" hear only about the leads assigned to them
            boolean all = guard.can("LEADS_VIEW");
            add(out, "META", "New Meta lead: %s (%s)", "select e.id, e.importedAt, e.fullName, coalesce(e.adName, e.formName) from MetaLead e where e.fullName <> '[deleted]'"
                    + (all ? "" : " and exists (select 1 from LeadAssignment a where a.leadType = META and a.entityId = e.id and a.assignedTo.email = :me)")
                    + " order by e.importedAt desc", all ? null : org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName());
        }
        return out.stream().sorted(Comparator.comparing(NewWork::at).reversed()).limit(SIZE).toList();
    }

    private void add(List<NewWork> out, String type, String message, String jpql) {
        add(out, type, message, jpql, null);
    }

    private void add(List<NewWork> out, String type, String message, String jpql, String me) {
        var query = em.createQuery(jpql, Object[].class).setMaxResults(SIZE);
        if (me != null) query.setParameter("me", me);
        for (Object[] r : query.getResultList()) {
            out.add(new NewWork(type + "-" + r[0], type, message.formatted(r[2], r[3]),
                    ((LocalDateTime) r[1]).atZone(ZoneId.systemDefault()).toInstant()));
        }
    }
}
