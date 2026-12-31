package com.vayurathaEcom.vayuecom.service.products;

import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.Refund;
import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.enums.PaymentType;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Sends the money back when a paid store order is cancelled.
 * The cancel is saved first (refund PENDING) and Razorpay is called after that, so a slow or failing
 * Razorpay never undoes the cancel. Orders cancelled before this existed have no refund status and are left alone.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderRefundService {
    public static final String NOT_APPLICABLE = "NOT_APPLICABLE";
    public static final String PENDING = "PENDING";
    public static final String PROCESSED = "PROCESSED";
    public static final String FAILED = "FAILED";
    private static final int MAX_AUTO_ATTEMPTS = 3;

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ExpoPushService expoPushService;
    private final RazorpayClient razorpayClient;
    private final PlatformTransactionManager transactionManager;

    /** A refund was started for this order, so it must stay cancelled. */
    public static boolean started(Order order) {
        String s = order.getRefundStatus();
        return PENDING.equals(s) || PROCESSED.equals(s) || FAILED.equals(s);
    }

    /** Call inside the transaction that cancels the order. */
    public void onCancelled(Order order) {
        if (started(order)) return;

        boolean paidOnline = order.getPaymentStatus() == PaymentStatus.SUCCESS
                && order.getPaymentType() != PaymentType.CASH_ON_DELIVERY;
        order.setRefundStatus(paidOnline ? PENDING : NOT_APPLICABLE);
        order.setRefundAttempts(0);
        orderRepository.save(order);
        if (!paidOnline) return;

        Long id = order.getId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // If the server stops here, syncRefunds() picks the order up later
                CompletableFuture.runAsync(() -> processQuietly(id));
            }
        });
    }

    /** Dashboard "Retry refund" button. */
    public void retry(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!FAILED.equals(order.getRefundStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order has no failed refund to retry");
        }
        process(orderId, true);
    }

    @Scheduled(fixedDelayString = "${order.refund.sync-ms:1800000}", initialDelay = 150000)
    public void syncRefunds() {
        for (Long id : orderRepository.findRefundsToSync(MAX_AUTO_ATTEMPTS)) {
            processQuietly(id);
        }
    }

    private void processQuietly(Long orderId) {
        try {
            process(orderId, false);
        } catch (Exception ex) {
            log.warn("Refund for order {} will be tried again: {}", orderId, ex.getMessage());
        }
    }

    /** One step for one order. The row lock keeps the app, the dashboard and the timer from refunding together. */
    void process(Long orderId, boolean manual) {
        Order notify = new TransactionTemplate(transactionManager).execute(tx -> {
            Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
            if (order == null) return null;

            String before = order.getRefundStatus();
            if (!PENDING.equals(before) && !FAILED.equals(before)) return null;
            if (FAILED.equals(before) && !manual && attempts(order) >= MAX_AUTO_ATTEMPTS) return null;

            if (order.getRefundId() != null) poll(order);
            else refund(order);
            orderRepository.save(order);

            boolean done = PROCESSED.equals(order.getRefundStatus());
            boolean gaveUp = FAILED.equals(order.getRefundStatus()) && !manual && attempts(order) == MAX_AUTO_ATTEMPTS;
            return done || gaveUp ? order : null;
        });
        if (notify != null) tellCustomer(notify);
    }

    private void refund(Order order) {
        order.setRefundAttempts(attempts(order) + 1);
        String paymentId = order.getPaymentId() == null ? "" : order.getPaymentId().trim();
        if (!paymentId.startsWith("pay_")) {
            fail(order, "No Razorpay payment ID on this order. Refund it manually.");
            return;
        }
        try {
            // Razorpay knows what was really paid (the order total is before any coupon)
            Payment payment = razorpayClient.payments.fetch(paymentId);
            long paid = number(payment.get("amount"));
            long alreadyRefunded = number(payment.get("amount_refunded"));
            order.setRefundAmount(BigDecimal.valueOf(paid, 2));

            if (paid > 0 && alreadyRefunded >= paid) {
                // Refunded from the Razorpay dashboard, or our last try worked but the answer was lost
                adoptExistingRefund(order, paymentId);
                return;
            }
            if ("authorized".equals(text(payment.get("status")))) {
                fail(order, "The payment was never captured, so there is nothing to refund. Check it in the Razorpay dashboard.");
                return;
            }

            JSONObject body = new JSONObject();
            body.put("amount", paid - alreadyRefunded);
            body.put("speed", "normal");
            body.put("notes", new JSONObject().put("order", order.getOrderId()));
            Refund refund = razorpayClient.payments.refund(paymentId, body);
            order.setRefundId(text(refund.get("id")));
            apply(order, text(refund.get("status")));
            log.info("Refund {} of ₹{} for order {}: {}", order.getRefundId(), order.getRefundAmount(),
                    order.getOrderId(), order.getRefundStatus());
        } catch (Exception ex) {
            log.error("Refund failed for order {}: {}", order.getOrderId(), ex.getMessage());
            fail(order, ex.getMessage());
        }
    }

    private void adoptExistingRefund(Order order, String paymentId) throws Exception {
        List<Refund> refunds = razorpayClient.payments.fetchAllRefunds(paymentId);
        Refund chosen = null;
        for (Refund r : refunds) {
            String status = text(r.get("status"));
            if ("failed".equals(status)) continue;
            if (chosen == null || "pending".equals(status)) chosen = r;
        }
        if (chosen != null) order.setRefundId(text(chosen.get("id")));
        apply(order, chosen == null ? "processed" : text(chosen.get("status")));
    }

    private void poll(Order order) {
        try {
            apply(order, text(razorpayClient.payments.fetchRefund(order.getRefundId()).get("status")));
        } catch (Exception ex) {
            log.warn("Could not check refund {} of order {}: {}", order.getRefundId(), order.getOrderId(), ex.getMessage());
        }
    }

    private void apply(Order order, String razorpayStatus) {
        switch (razorpayStatus) {
            case "processed" -> {
                order.setRefundStatus(PROCESSED);
                order.setRefundFailureReason(null);
                order.setRefundedAt(LocalDateTime.now());
                order.setPaymentStatus(PaymentStatus.REFUNDED);
            }
            case "failed" -> {
                order.setRefundId(null); // allows a new refund
                fail(order, "Razorpay marked the refund as failed");
            }
            default -> {
                order.setRefundStatus(PENDING);
                order.setRefundFailureReason(null);
            }
        }
    }

    private static void fail(Order order, String reason) {
        order.setRefundStatus(FAILED);
        String r = reason == null || reason.isBlank() ? "Refund failed" : reason;
        order.setRefundFailureReason(r.length() > 480 ? r.substring(0, 480) : r);
    }

    private void tellCustomer(Order order) {
        boolean done = PROCESSED.equals(order.getRefundStatus());
        String amount = order.getRefundAmount() == null ? "" : "₹" + order.getRefundAmount().stripTrailingZeros().toPlainString() + " ";
        try {
            userRepository.findById(order.getUserId())
                    .map(u -> u.getPushToken())
                    .filter(t -> !t.isBlank())
                    .ifPresent(token -> expoPushService.sendPushNotification(token,
                            done ? "Refund processed" : "Refund delayed",
                            done ? "Your refund " + amount + "for order " + order.getOrderId()
                                    + " has been sent to your original payment method."
                                    : "We couldn't send your refund " + amount + "for order " + order.getOrderId()
                                    + " yet. Our team is checking it.",
                            Map.of("orderId", order.getOrderId(), "type", "ORDER_STATUS", "target", "TrackOrders")));
        } catch (Exception ex) {
            log.warn("Refund push failed for order {}: {}", order.getOrderId(), ex.getMessage());
        }
    }

    private static int attempts(Order order) {
        return order.getRefundAttempts() == null ? 0 : order.getRefundAttempts();
    }

    private static long number(Object v) {
        return v instanceof Number n ? n.longValue() : 0;
    }

    private static String text(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}
