package com.vayurathaEcom.vayuecom.service;

import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import com.vayurathaEcom.vayuecom.repository.ServiceEnrollmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The app only tells us "I paid, here is the payment id". Never trust that: ask Razorpay whether the
 * payment is real, covers the bill, was made for this purpose and was not used for another booking/order.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentProofService {

    /** The app rounds the bill, so allow a tiny difference. */
    private static final long TOLERANCE_PAISE = 200;
    private static final Set<String> PAID = Set.of("captured", "authorized");

    private static final long CLAIM_MS = 30_000;

    /** Payment ids being used right now, so two requests at the same moment cannot share one payment. */
    private final Map<String, Long> claims = new ConcurrentHashMap<>();

    private final RazorpayClient razorpayClient;
    private final OrderRepository orderRepository;
    private final ServiceEnrollmentRepository serviceEnrollmentRepository;

    /** @param receiptPrefix start of the receipt we put on the Razorpay order when it was created */
    public void requirePaid(String paymentId, BigDecimal expected, String receiptPrefix) {
        String id = paymentId == null ? "" : paymentId.trim();
        if (!id.matches("^pay_[A-Za-z0-9]{6,40}$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment details are not valid. Please try the payment again");
        }
        if (orderRepository.existsByPaymentId(id) || serviceEnrollmentRepository.existsByPaymentReference(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment is already used. Please check your orders and bookings");
        }

        claim(id);
        try {
            checkWithRazorpay(id, expected, receiptPrefix);
        } catch (RuntimeException e) {
            claims.remove(id);
            throw e;
        }
    }

    private void claim(String id) {
        long now = System.currentTimeMillis();
        claims.values().removeIf(since -> now - since > CLAIM_MS);
        if (claims.putIfAbsent(id, now) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment is already being processed. Please check your orders and bookings");
        }
    }

    private void checkWithRazorpay(String id, BigDecimal expected, String receiptPrefix) {
        String status;
        String currency;
        String receipt;
        long amount;
        try {
            Payment payment = razorpayClient.payments.fetch(id);
            status = text(payment.get("status"));
            currency = text(payment.get("currency"));
            amount = Long.parseLong(text(payment.get("amount")));
            String orderId = text(payment.get("order_id"));
            receipt = orderId.startsWith("order_") ? text(razorpayClient.orders.fetch(orderId).get("receipt")) : "";
        } catch (Exception e) {
            log.error("Could not check payment {} with Razorpay", id, e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "We could not confirm your payment right now. Please do not pay again. Contact support with payment ID " + id);
        }

        long expectedPaise = expected.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValue();
        if (!PAID.contains(status) || !"INR".equals(currency)
                || amount + TOLERANCE_PAISE < expectedPaise || !receipt.startsWith(receiptPrefix)) {
            log.warn("Payment {} rejected: status={} amount={} expected={} receipt={}", id, status, amount, expectedPaise, receipt);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Your payment does not match this order. If money was deducted, contact support with payment ID " + id);
        }
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
