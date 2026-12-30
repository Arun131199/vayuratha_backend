package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.DashboardInsights;
import com.vayurathaEcom.vayuecom.DTO.response.DashboardInsights.*;
import com.vayurathaEcom.vayuecom.enitity.CourseBatchSlot;
import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.enitity.RpcBatchSlot;
import com.vayurathaEcom.vayuecom.enums.OrderStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Sales, pending work, stock and batches for the admin dashboard. Each part needs that module's READ permission. */
@Service
public class DashboardInsightsService {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
    private static final int MONTHS = 6;
    private static final int LOW_STOCK = 5;
    private static final String LATE_PILOTS = "LATE_PILOTS";

    @PersistenceContext
    private EntityManager em;

    private final com.vayurathaEcom.vayuecom.service.pilot.LiveMapService liveMap;

    public DashboardInsightsService(com.vayurathaEcom.vayuecom.service.pilot.LiveMapService liveMap) {
        this.liveMap = liveMap;
    }

    @Transactional(readOnly = true)
    public DashboardInsights load() {
        Set<String> allowed = permissions();
        boolean orders = allowed.contains("ORDER_READ");
        boolean services = allowed.contains("SERVICE_ENROLLMENT_READ");
        boolean courses = allowed.contains("COURSE_ENROLLMENT_READ");
        boolean rpc = allowed.contains("RPC_READ");
        boolean products = allowed.contains("PRODUCT_READ");

        return new DashboardInsights(
                sales(allowed),
                attention(allowed, orders, services, rpc, products),
                products ? products("p.totalSold > 0", "p.totalSold desc, p.id") : List.of(),
                products ? products("p.stock <= " + LOW_STOCK, "p.stock, p.productName") : List.of(),
                batches(courses, rpc),
                orders ? recentOrders() : List.of(),
                services || allowed.contains("PILOT_READ") ? pilots() : null);
    }

    /** The same sales rules as the monthly chart, for any dates the staff member picks. */
    @Transactional(readOnly = true)
    public Period period(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The start date must be on or before the end date");
        }
        Set<String> allowed = permissions();
        LocalDateTime start = startOf(from);
        LocalDateTime end = startOf(to.plusDays(1));

        List<AmountItem> sales = new ArrayList<>();
        salesRows(allowed, start, end).forEach((key, rows) -> sales.add(new AmountItem(key, rows.stream()
                .filter(r -> r[1] != null)
                .map(r -> new BigDecimal(r[1].toString()))
                .reduce(BigDecimal.ZERO, BigDecimal::add))));
        BigDecimal total = sales.isEmpty() ? null
                : sales.stream().map(AmountItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<CountItem> counts = new ArrayList<>();
        if (allowed.contains("ORDER_READ")) counts.add(between("ORDERS", "Order", "orderedAt", start, end));
        if (allowed.contains("SERVICE_ENROLLMENT_READ")) counts.add(between("SERVICE_BOOKINGS", "ServiceEnrollment", "createdAt", start, end));
        if (allowed.contains("COURSE_ENROLLMENT_READ")) counts.add(between("COURSE_ENROLLMENTS", "CourseEnrollment", "enrolledAt", start, end));
        if (allowed.contains("RPC_READ")) counts.add(between("RPC", "RpcEnroll", "createdAt", start, end));
        if (allowed.contains("USER_READ")) counts.add(between("NEW_USERS", "User", "createdAt", start, end));
        return new Period(from, to, total, sales, counts);
    }

    // ---- Sales ----

    private Sales sales(Set<String> allowed) {
        YearMonth current = YearMonth.from(LocalDate.now(IST));
        List<YearMonth> months = IntStream.range(0, MONTHS).mapToObj(i -> current.minusMonths(MONTHS - 1L - i)).toList();
        Map<String, List<Object[]>> sold = salesRows(allowed,
                startOf(months.getFirst().atDay(1)), startOf(current.plusMonths(1).atDay(1)));
        if (sold.isEmpty()) return null;

        List<SalesSeries> series = new ArrayList<>();
        sold.forEach((key, rows) -> {
            Map<YearMonth, BigDecimal> perMonth = new HashMap<>();
            for (Object[] row : rows) {
                if (row[1] == null) continue;
                perMonth.merge(YearMonth.from(toIst((LocalDateTime) row[0])), new BigDecimal(row[1].toString()), BigDecimal::add);
            }
            series.add(new SalesSeries(key, months.stream().map(m -> perMonth.getOrDefault(m, BigDecimal.ZERO)).toList()));
        });
        return new Sales(monthTotal(series, MONTHS - 1), monthTotal(series, MONTHS - 2),
                months.stream().map(MONTH::format).toList(), series);
    }

    /** [time, amount] of each sale by source, only for the modules this staff member can read. */
    private Map<String, List<Object[]>> salesRows(Set<String> allowed, LocalDateTime from, LocalDateTime to) {
        Map<String, List<Object[]>> sold = new LinkedHashMap<>();
        if (allowed.contains("ORDER_READ")) {
            // Nobody marks a cash on delivery order as paid, so a delivered one counts as paid
            Map<Boolean, List<Object[]>> byPaid = rows("""
                    select o.orderedAt, o.totalAmount, o.paymentStatus, o.paymentType, o.orderStatus from Order o
                    where o.orderedAt >= :from and o.orderedAt < :to
                    and o.orderStatus not in (CANCELLED, RETURNED, REFUNDED)""", from, to).stream()
                    .collect(Collectors.partitioningBy(r -> r[2] == PaymentStatus.SUCCESS
                            || (r[3] == PaymentType.CASH_ON_DELIVERY && r[4] == OrderStatus.DELIVERED)));
            sold.put("STORE_PAID", byPaid.get(true));
            sold.put("STORE_PENDING", byPaid.get(false));
        }
        if (allowed.contains("SERVICE_ENROLLMENT_READ")) sold.put("SERVICE", rows("""
                select e.createdAt, e.amount from ServiceEnrollment e
                where e.createdAt >= :from and e.createdAt < :to and e.paymentStatus = 'PAID' and e.cancelledAt is null""", from, to));
        // The paid amount is not stored for courses, so today's price is used
        if (allowed.contains("COURSE_ENROLLMENT_READ")) sold.put("COURSE", rows("""
                select e.enrolledAt, e.course.coursePrice from CourseEnrollment e
                where e.enrolledAt >= :from and e.enrolledAt < :to
                and e.paymentStatus = SUCCESS and e.status not in (CANCELLED, DROPPED)""", from, to));
        if (allowed.contains("RPC_READ")) sold.put("RPC", rows("""
                select e.createdAt, e.amountPaid from RpcEnroll e
                where e.createdAt >= :from and e.createdAt < :to
                and e.paymentStatus = SUCCESS and e.status not in (CANCELLED, DROPPED)""", from, to));
        return sold;
    }

    private static BigDecimal monthTotal(List<SalesSeries> series, int month) {
        return series.stream().map(s -> s.values().get(month)).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<Object[]> rows(String jpql, LocalDateTime from, LocalDateTime to) {
        return em.createQuery(jpql, Object[].class).setParameter("from", from).setParameter("to", to).getResultList();
    }

    // ---- Counts ----

    /** Work that waits for staff. Archived records are left out, the same as on the booking pages. */
    private List<CountItem> attention(Set<String> allowed, boolean orders, boolean services, boolean rpc, boolean products) {
        List<CountItem> out = new ArrayList<>();
        if (orders) {
            out.add(count("ORDERS_TO_SHIP", "Order e where e.orderStatus in (PENDING, CONFIRMED, PROCESSING)" + notArchived("PRODUCT")));
            out.add(count("FAILED_ORDER_REFUNDS", "Order e where e.refundStatus = 'FAILED'"));
            out.add(count("REPLACEMENTS", "OrderReplacement e where e.status = PENDING" + notArchived("REPLACEMENT")));
        }
        if (services) {
            out.add(count("BOOKINGS_WITHOUT_PILOT", """
                    ServiceEnrollment e where e.paymentStatus = 'PAID' and e.assignedPilotId is null and e.cancelledAt is null
                    and e.status not in (COMPLETED, REJECTED, DROPPED, CANCELLED)""" + notArchived("SERVICE")));
            out.add(count("PILOT_CANCELLED_JOBS", """
                    ServiceEnrollment e where e.paymentStatus = 'PAID' and e.assignedPilotId is null and e.cancelledAt is null
                    and e.status not in (COMPLETED, REJECTED, DROPPED, CANCELLED)
                    and exists (select c.id from PilotJobCancellation c where c.enrollmentId = e.id)""" + notArchived("SERVICE")));
            out.add(count("FAILED_REFUNDS", "ServiceEnrollment e where e.refundStatus = 'FAILED'"));
        }
        if (services || allowed.contains("LIVE_MAP_VIEW")) out.add(new CountItem(LATE_PILOTS, liveMap.lateJobs()));
        if (allowed.contains("PILOT_READ")) {
            out.add(count("PILOT_KYC", "Pilot e where e.kycStatus = SUBMITTED"));
            out.add(count("PAYOUT_ACCOUNTS", "PilotPayoutAccount e where e.status = PENDING_REVIEW"));
        }
        if (rpc) out.add(count("RPC_REVIEW", "RpcEnroll e where e.status in (PENDING, UNDER_REVIEW)" + notArchived("RPC")));
        if (products) out.add(count("LOW_STOCK", "ProductEntity e where e.isActive = true and e.stock <= " + LOW_STOCK));
        if (allowed.contains("REPAIR_READ")) out.add(count("REPAIRS", "DroneRepairRequest e where e.status = PENDING" + notArchived("REPAIR")));
        if (allowed.contains("BUSINESS_ENQUIRY_READ")) out.add(count("BUSINESS_ENQUIRIES", "BusinessEnquiry e where e.status = NEW" + notArchived("BUSINESS")));
        if (allowed.contains("JOB_READ")) out.add(count("JOB_APPLICATIONS", "JobApplication e where e.status = APPLIED"));
        if (allowed.contains("TASK_READ")) {
            out.add(new CountItem("OVERDUE_TASKS", em.createQuery(
                            "select count(e) from TaskEntity e where e.status = PENDING and e.dueDate < :today", Long.class)
                    .setParameter("today", LocalDate.now(IST)).getSingleResult()));
        }
        return out.stream().filter(i -> i.count() > 0)
                // A customer is waiting right now, so late pilots always come first
                .sorted(Comparator.comparing((CountItem i) -> !LATE_PILOTS.equals(i.key()))
                        .thenComparing(Comparator.comparingLong(CountItem::count).reversed())).toList();
    }

    private CountItem count(String key, String fromWhere) {
        return new CountItem(key, em.createQuery("select count(e) from " + fromWhere, Long.class).getSingleResult());
    }

    private CountItem between(String key, String entity, String time, LocalDateTime from, LocalDateTime to) {
        return new CountItem(key, em.createQuery(
                        "select count(e) from %s e where e.%s >= :from and e.%s < :to".formatted(entity, time, time), Long.class)
                .setParameter("from", from).setParameter("to", to).getSingleResult());
    }

    private static String notArchived(String leadType) {
        return " and not exists (select 1 from ArchivedRecord a where a.leadType = " + leadType + " and a.entityId = e.id)";
    }

    // ---- Lists ----

    private List<ProductItem> products(String where, String orderBy) {
        return em.createQuery("select p from ProductEntity p where p.isActive = true and " + where + " order by " + orderBy, ProductEntity.class)
                .setMaxResults(6).getResultStream()
                .map(p -> new ProductItem(p.getId(), p.getProductName(), p.getMainImage(),
                        p.getStock() == null ? 0 : p.getStock(), p.getTotalSold() == null ? 0 : p.getTotalSold()))
                .toList();
    }

    private List<BatchItem> batches(boolean courses, boolean rpc) {
        LocalDate today = LocalDate.now(IST);
        Stream<BatchItem> rpcBatches = !rpc ? Stream.empty() : em.createQuery(
                        "select b from RpcBatchSlot b where b.batchDate >= :today order by b.batchDate", RpcBatchSlot.class)
                .setParameter("today", today).setMaxResults(6).getResultStream()
                .map(b -> new BatchItem(b.getId(), "RPC", b.getRpto() == null ? "RPC batch" : "RPC · " + b.getRpto().getName(), b.getBatchDate(), b.getBookedStudents(), b.getMaxStudents()));
        Stream<BatchItem> courseBatches = !courses ? Stream.empty() : em.createQuery(
                        "select b from CourseBatchSlot b join fetch b.course where b.startDate >= :today order by b.startDate", CourseBatchSlot.class)
                .setParameter("today", today).setMaxResults(6).getResultStream()
                .map(b -> new BatchItem(b.getId(), "COURSE", b.getCourse().getCourseName(), b.getStartDate(), b.getBookedStudents(), b.getMaxStudents()));
        return Stream.concat(rpcBatches, courseBatches).sorted(Comparator.comparing(BatchItem::date)).limit(6).toList();
    }

    private List<OrderItem> recentOrders() {
        return em.createQuery("select e from Order e where e.orderedAt is not null" + notArchived("PRODUCT") + " order by e.orderedAt desc", Order.class)
                .setMaxResults(6).getResultStream()
                .map(o -> new OrderItem(o.getId(), o.getOrderId(), o.getCustomerName(), o.getTotalAmount(),
                        String.valueOf(o.getOrderStatus()), o.getPaymentType() == null ? null : o.getPaymentType().name(), o.getOrderedAt()))
                .toList();
    }

    private PilotSummary pilots() {
        return new PilotSummary(
                count("", "Pilot e where e.status = APPROVED").count(),
                count("", "Pilot e where e.status = APPROVED and e.online = true").count(),
                count("", "ServiceEnrollment e where e.pilotJobStatus in (ASSIGNED, ARRIVED, IN_PROGRESS)").count());
    }

    // ---- Helpers ----

    static Set<String> permissions() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? Set.of() : auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a != null && a.startsWith("PERMISSION_"))
                .map(a -> a.substring("PERMISSION_".length()))
                .collect(Collectors.toSet());
    }

    /** Saved times use the server's own time zone; days and months here are Indian ones. */
    static LocalDateTime startOf(LocalDate istDay) {
        return istDay.atStartOfDay(IST).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    static LocalDate toIst(LocalDateTime saved) {
        return saved.atZone(ZoneId.systemDefault()).withZoneSameInstant(IST).toLocalDate();
    }
}
