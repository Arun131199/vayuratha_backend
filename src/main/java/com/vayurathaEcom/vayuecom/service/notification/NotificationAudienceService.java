package com.vayurathaEcom.vayuecom.service.notification;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enitity.UserEngagementItem;
import com.vayurathaEcom.vayuecom.enums.*;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationLogRepository;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationUserRepository;
import com.vayurathaEcom.vayuecom.repository.notification.UserEngagementItemRepository;
import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.AudienceUser;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationAudienceService {
    private static final List<EnrollmentStatus> COURSE_PENDING_STATUSES=
            List.of(EnrollmentStatus.PAYMENT_PENDING,EnrollmentStatus.PAYMENT_APPROVED);

    private static final List<EnrollmentStatus> SERVICE_PENDING_STATUSES=List.of(EnrollmentStatus.PAYMENT_PENDING);

    private final UserEngagementItemRepository engagementItems;
    private final NotificationLogRepository logs;
    private final NotificationUserRepository users;

    @PersistenceContext
    private EntityManager em;

    private static final class Candidate{
        final List<String> lables=new ArrayList<>();
        LocalDateTime since;
        BigDecimal balance;

        void add(String lable, LocalDateTime time) {
            if (lable != null && !lable.isBlank()) {
                lables.add(lable);
            }

            if (time != null && (since == null || time.isAfter(since))) {
                since = time;
            }
        }
    }

    public List<AudienceUser> audience(NotificationSegment segment,int minAgeHours){
        LocalDateTime cutoff=LocalDateTime.now().minusHours(Math.max(0, minAgeHours));
        Map<Long,Candidate> candidates=switch (segment){
            case CART_PRODUCTS -> fromEngagement(Source.CART,ItemType.PRODUCT,cutoff);
            case CART_SERVICES -> fromEngagement(Source.CART, ItemType.SERVICE, cutoff);
            case WISHLIST_COURSES -> fromEngagement(Source.WISHLIST, ItemType.COURSE, cutoff);
            case WISHLIST_PRODUCTS -> fromEngagement(Source.WISHLIST, ItemType.PRODUCT, cutoff);
            case WISHLIST_SERVICES -> fromEngagement(Source.WISHLIST, ItemType.SERVICE, cutoff);
            case PENDING_PAYMENT_COURSES -> pendingCourses(cutoff);
            case BALANCE_DUE_COURSES -> balanceDue(cutoff);
            case PENDING_PAYMENT_PRODUCTS -> pendingOrders(cutoff);
            case PENDING_PAYMENT_SERVICES -> pendingServices(cutoff);
        };
        if(candidates.isEmpty()){
            return List.of();
        }

        Map<Long, User> userMap = users.findActiveByIds(candidates.keySet()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        if(userMap.isEmpty()){
            return List.of();
        }

        Map<Long,LocalDateTime> lastNotified=new HashMap<>();
        for(Object[] row:logs.lastNotified(segment.name(),userMap.keySet())){
            lastNotified.put((Long) row[0],(LocalDateTime)row[1]);
        }

        List<AudienceUser> result=new ArrayList<>();
        candidates.forEach((userId, candidate) -> {
            User user = userMap.get(userId);
            if (user == null) {
                return;
            }
            result.add(new AudienceUser(
                    userId,
                    user.getName(),
                    user.getMobile(),
                    user.getEmail(),
                    user.getPushToken() != null && !user.getPushToken().isBlank(),
                    candidate.lables.size(),
                    summarize(candidate.lables),
                    candidate.since,
                    lastNotified.get(userId),
                    candidate.balance));
        });

        result.sort(Comparator.comparing(AudienceUser::since, Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    //cart|wishlist (mobile sync)
    private Map<Long, Candidate> fromEngagement(Source source, ItemType type, LocalDateTime cutoff) {
        Map<Long, Candidate> map = new LinkedHashMap<>();
        for (UserEngagementItem item : engagementItems.findBySegment(source, type, cutoff)) {
            map.computeIfAbsent(item.getUserId(), id -> new Candidate())
                    .add(item.getItemName() != null ? item.getItemName() : "Item", item.getAddedAt());
        }
        return map;
    }

    private Map<Long, Candidate> pendingOrders(LocalDateTime cutoff) {
        List<Object[]> rows = em.createQuery("""
                        select o.userId, o.orderId, o.totalAmount, o.orderedAt
                        from com.vayurathaEcom.vayuecom.enitity.Order o
                        where o.paymentStatus = :paymentStatus
                          and o.orderStatus = :orderStatus
                          and o.userId is not null
                          and (o.paymentType is null or o.paymentType <> :cod)
                          and (o.orderedAt is null or o.orderedAt <= :cutoff)
                        """, Object[].class)
                .setParameter("paymentStatus", PaymentStatus.PENDING)
                .setParameter("orderStatus", OrderStatus.PENDING)
                .setParameter("cod", PaymentType.CASH_ON_DELIVERY)
                .setParameter("cutoff", cutoff)
                .getResultList();

        Map<Long, Candidate> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            BigDecimal amount = row[2] == null ? null : ((BigDecimal) row[2]).setScale(0, RoundingMode.HALF_UP);
            String label = "Order " + row[1] + (amount != null ? " (₹" + amount + ")" : "");
            map.computeIfAbsent((Long) row[0], id -> new Candidate()).add(label, (LocalDateTime) row[3]);
        }
        return map;
    }

    private Map<Long, Candidate> pendingCourses(LocalDateTime cutoff) {
        List<Object[]> rows = em.createQuery("""
                        select ce.userId, c.courseName, ce.updatedAt
                        from CourseEnrollment ce join ce.course c
                        where ce.paymentStatus = :paymentStatus
                          and ce.status in :statuses
                          and ce.userId is not null
                          and (ce.updatedAt is null or ce.updatedAt <= :cutoff)
                        """, Object[].class)
                .setParameter("paymentStatus", PaymentStatus.PENDING)
                .setParameter("statuses", COURSE_PENDING_STATUSES)
                .setParameter("cutoff", cutoff)
                .getResultList();

        Map<Long, Candidate> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            map.computeIfAbsent((Long) row[0], id -> new Candidate()).add((String) row[1], (LocalDateTime) row[2]);
        }
        return map;
    }

    /** Paid the initial amount, not the rest. One reminder covers all courses of a customer, with the whole balance. */
    private Map<Long, Candidate> balanceDue(LocalDateTime cutoff) {
        List<EnrollmentStatus> closed = List.of(EnrollmentStatus.REJECTED, EnrollmentStatus.DROPPED, EnrollmentStatus.CANCELLED);
        List<Object[]> rows = new ArrayList<>(em.createQuery("""
                        select ce.userId, c.courseName, ce.enrolledAt, ce.totalFee - ce.amountPaid
                        from CourseEnrollment ce join ce.course c
                        where ce.paymentStatus = :paid and ce.status not in :closed and ce.userId is not null
                          and ce.amountPaid < ce.totalFee and ce.enrolledAt <= :cutoff
                        """, Object[].class)
                .setParameter("paid", PaymentStatus.SUCCESS).setParameter("closed", closed).setParameter("cutoff", cutoff).getResultList());
        rows.addAll(em.createQuery("""
                        select r.userId, 'RPC training', r.createdAt, r.totalFee - r.amountPaid
                        from RpcEnroll r
                        where r.paymentStatus = :paid and r.status not in :closed and r.userId is not null
                          and r.amountPaid < r.totalFee and r.createdAt <= :cutoff
                        """, Object[].class)
                .setParameter("paid", PaymentStatus.SUCCESS).setParameter("closed", closed).setParameter("cutoff", cutoff).getResultList());

        Map<Long, Candidate> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            Candidate c = map.computeIfAbsent((Long) row[0], id -> new Candidate());
            c.add(((String) row[1]).trim(), (LocalDateTime) row[2]);
            c.balance = (c.balance == null ? BigDecimal.ZERO : c.balance).add((BigDecimal) row[3]);
        }
        return map;
    }

    private Map<Long, Candidate> pendingServices(LocalDateTime cutoff) {
        List<Object[]> rows = em.createQuery("""
                        select se.mobileNumber, se.email, se.serviceName, se.updatedAt
                        from ServiceEnrollment se
                        where se.status in :statuses
                          and (se.updatedAt is null or se.updatedAt <= :cutoff)
                        """, Object[].class)
                .setParameter("statuses", SERVICE_PENDING_STATUSES)
                .setParameter("cutoff", cutoff)
                .getResultList();

        if (rows.isEmpty()) {
            return new LinkedHashMap<>();
        }

        // service_enrollment has no userId, so match the app user by mobile / email
        Set<String> mobiles = new HashSet<>();
        Set<String> emails = new HashSet<>();
        for (Object[] row : rows) {
            if (row[0] != null && !((String) row[0]).isBlank()) {
                mobiles.add(((String) row[0]).trim());
            }
            if (row[1] != null && !((String) row[1]).isBlank()) {
                emails.add(((String) row[1]).trim().toLowerCase(Locale.ROOT));
            }
        }

        List<User> matched = users.findActiveByContacts(nonEmpty(mobiles), nonEmpty(emails));
        Map<String, Long> byMobile = new HashMap<>();
        Map<String, Long> byEmail = new HashMap<>();
        for (User user : matched) {
            if (user.getMobile() != null) {
                byMobile.put(user.getMobile().trim(), user.getId());
            }
            if (user.getEmail() != null) {
                byEmail.put(user.getEmail().trim().toLowerCase(Locale.ROOT), user.getId());
            }
        }

        Map<Long, Candidate> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            Long userId = row[0] != null ? byMobile.get(((String) row[0]).trim()) : null;
            if (userId == null && row[1] != null) {
                userId = byEmail.get(((String) row[1]).trim().toLowerCase(Locale.ROOT));
            }
            if (userId == null) {
                continue;
            }
            map.computeIfAbsent(userId, id -> new Candidate()).add((String) row[2], (LocalDateTime) row[3]);
        }
        return map;
    }

    private Collection<String> nonEmpty(Set<String> values) {
        return values.isEmpty() ? List.of("-") : values;
    }

    private String summarize(List<String> labels) {
        if (labels.isEmpty()) {
            return "-";
        }
        List<String> head = labels.stream().limit(3).toList();
        String text = String.join(", ", head);
        return labels.size() > 3 ? text + " +" + (labels.size() - 3) + " more" : text;
    }
}
