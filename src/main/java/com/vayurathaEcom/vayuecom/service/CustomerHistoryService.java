package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.security.AccessGuard;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Everything one customer did, newest first, for the dashboard. Staff see only the kinds they may read. */
@Service
@RequiredArgsConstructor
public class CustomerHistoryService {

    private static final int MAX_PER_KIND = 200;

    /** id: opens the record in the dashboard. note: refund, cancel reason, review text and similar. */
    public record HistoryItem(String kind, Long id, String code, String title, BigDecimal amount, String status, String note, LocalDateTime at) {}

    private final EntityManager em;
    private final UserRepository users;
    private final AccessGuard guard;

    @Transactional(readOnly = true)
    public List<HistoryItem> history(Long userId) {
        User user = users.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found"));
        // Service bookings are linked by email only
        String email = user.getEmail() == null ? "" : user.getEmail().trim().toLowerCase();
        List<HistoryItem> out = new ArrayList<>();

        if (guard.can("ORDER_READ")) {
            for (var o : list("select o from Order o where o.userId = :v order by o.orderedAt desc", com.vayurathaEcom.vayuecom.enitity.Order.class, userId)) {
                List<String> names = o.getItems() == null ? List.of() : o.getItems().stream().map(i -> (i.getProduct() == null ? "Product" : i.getProduct().getProductName()) + " × " + i.getQuantity()).toList();
                out.add(new HistoryItem("ORDER", o.getId(), o.getOrderId(), String.join(", ", names), o.getTotalAmount(), text(o.getOrderStatus()),
                        refund(o.getRefundStatus(), o.getRefundAmount()), o.getOrderedAt()));
            }
            for (var r : list("select r from OrderReplacement r where r.userId = :v order by r.createdAt desc", com.vayurathaEcom.vayuecom.enitity.OrderReplacement.class, userId)) {
                out.add(new HistoryItem("REPLACEMENT", r.getId(), r.getReplacementId(), "Order " + r.getOrder().getOrderId(), null, text(r.getStatus()), r.getReason(), r.getCreatedAt()));
            }
        }
        if (guard.can("SERVICE_ENROLLMENT_READ", "ORDER_READ")) {
            for (var s : list("select s from ServiceEnrollment s where lower(s.email) = :v order by s.createdAt desc", com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment.class, email)) {
                String when = s.getBookingDate() + ", " + s.getSlotTime() + (s.getAssignedPilotName() == null ? "" : " · Pilot " + s.getAssignedPilotName());
                out.add(new HistoryItem("SERVICE", s.getId(), s.getServiceEnrollmentId(), s.getServiceName(), s.getAmount(), text(s.getStatus()),
                        join(when, s.getCancelReasonText() == null ? null : "Cancelled: " + s.getCancelReasonText(), refund(s.getRefundStatus(), s.getRefundAmount())), s.getCreatedAt()));
            }
            for (var r : list("select r from JobReview r where r.reviewer = com.vayurathaEcom.vayuecom.enums.pilots.ReviewerRole.CUSTOMER and lower(r.customerEmail) = :v order by r.createdAt desc", com.vayurathaEcom.vayuecom.enitity.pilot.JobReview.class, email)) {
                out.add(new HistoryItem("PILOT_REVIEW", r.getEnrollmentId(), null, r.getServiceName(), null, r.getRating() + " of 5", r.getComment(), r.getCreatedAt()));
            }
        }
        if (guard.can("COURSE_ENROLLMENT_READ", "ORDER_READ")) {
            for (var c : list("select c from CourseEnrollment c join fetch c.course where c.userId = :v order by c.enrolledAt desc", com.vayurathaEcom.vayuecom.enitity.course.CourseEnrollment.class, userId)) {
                out.add(new HistoryItem("COURSE", c.getId(), c.getEnrollmentId(), c.getCourse().getCourseName(), null, text(c.getStatus()),
                        c.getPaymentStatus() == null ? null : "Payment " + text(c.getPaymentStatus()).toLowerCase(), c.getEnrolledAt()));
            }
        }
        if (guard.can("RPC_READ")) {
            for (var r : list("select r from RpcEnroll r where r.userId = :v order by r.createdAt desc", com.vayurathaEcom.vayuecom.enitity.RpcEnroll.class, userId)) {
                out.add(new HistoryItem("RPC", r.getId(), r.getEnrollmentId(), "Remote Pilot Certificate", r.getAmountPaid(), text(r.getStatus()), null, r.getCreatedAt()));
            }
        }
        if (guard.can("REPAIR_READ")) {
            for (var r : list("select r from DroneRepairRequest r where r.userId = :v order by r.createdAt desc", com.vayurathaEcom.vayuecom.enitity.repairs.DroneRepairRequest.class, userId)) {
                out.add(new HistoryItem("REPAIR", r.getId(), null, r.getDroneModel(), r.getEstimatedCost(), text(r.getStatus()), r.getProblemType(), r.getCreatedAt()));
            }
        }
        if (guard.can("PRODUCT_READ")) {
            for (var r : list("select r from ProductReview r join fetch r.product where r.userId = :v order by r.createdAt desc", com.vayurathaEcom.vayuecom.enitity.ProductReview.class, userId)) {
                out.add(new HistoryItem("PRODUCT_REVIEW", r.getProduct().getId(), null, r.getProduct().getProductName(), null, r.getRating() + " of 5", r.getReview(), r.getCreatedAt()));
            }
        }
        if (guard.can("JOB_READ")) {
            for (Object[] a : list("select a.id, j.title, a.status, a.appliedAt from JobApplication a, JobPosting j where j.id = a.jobId and a.userId = :v order by a.appliedAt desc", Object[].class, userId)) {
                out.add(new HistoryItem("JOB_APPLICATION", (Long) a[0], null, (String) a[1], null, text(a[2]), null, (LocalDateTime) a[3]));
            }
        }
        out.sort(Comparator.comparing(HistoryItem::at, Comparator.nullsLast(Comparator.reverseOrder())));
        return out;
    }

    private <T> List<T> list(String query, Class<T> type, Object value) {
        return em.createQuery(query, type).setParameter("v", value).setMaxResults(MAX_PER_KIND).getResultList();
    }

    private static String text(Object status) {
        return status == null ? null : status.toString();
    }

    private static String refund(String status, BigDecimal amount) {
        return status == null || amount == null || amount.signum() <= 0 ? null
                : "Refund ₹" + amount.stripTrailingZeros().toPlainString() + " " + status.toLowerCase();
    }

    private static String join(String... parts) {
        return String.join(" · ", java.util.Arrays.stream(parts).filter(java.util.Objects::nonNull).toList());
    }
}
