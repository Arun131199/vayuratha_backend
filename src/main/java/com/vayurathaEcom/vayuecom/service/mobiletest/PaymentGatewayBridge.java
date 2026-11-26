package com.vayurathaEcom.vayuecom.service.mobiletest;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import com.vayurathaEcom.vayuecom.enitity.MobileTestPayment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentGatewayBridge {

    public record GatewayOrder(String orderId, Map<String, Object> clientData) {
    }

    private final RazorpayClient razorpayClient;

    @Value("${razorpay.key-id:${RAZORPAY_KEY_ID:}}")
    private String razorpayKeyId;

    @Value("${razorpay.key-secret:${RAZORPAY_KEY_SECRET:}}")
    private String razorpayKeySecret;

    public GatewayOrder createOrder(MobileTestPayment payment) {
        if (razorpayKeyId == null || razorpayKeyId.isBlank()
                || razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            log.error("Razorpay keys are not configured");
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Payment configuration error");
        }

        try {
            long amountInPaise = payment.getAmount()
                    .setScale(2, RoundingMode.HALF_UP)
                    .movePointRight(2)
                    .longValueExact();

            JSONObject options = new JSONObject();
            options.put("amount", amountInPaise);
            options.put("currency", "INR");
            options.put("receipt", "MOBILETEST_" + payment.getId());

            Order order = razorpayClient.orders.create(options);
            String orderId = order.get("id");

            log.info("Mobile test Razorpay order created: orderId={}, paymentId={}", orderId, payment.getId());

            Map<String, Object> clientData = new LinkedHashMap<>();
            clientData.put("keyId", razorpayKeyId);
            clientData.put("razorpayOrderId", orderId);
            clientData.put("amount", amountInPaise);
            clientData.put("currency", "INR");
            return new GatewayOrder(orderId, clientData);

        } catch (Exception e) {
            log.error("Mobile test order creation failed: {}", e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to create payment order");
        }
    }

    public boolean verify(MobileTestPayment payment, String orderId, String gatewayPaymentId, String signature) {
        if (razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            log.error("Razorpay key secret is not configured");
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Payment configuration error");
        }
        if (signature == null || signature.isBlank()) {
            return false;
        }

        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", orderId);
            attributes.put("razorpay_payment_id", gatewayPaymentId);
            attributes.put("razorpay_signature", signature);

            boolean verified = Utils.verifyPaymentSignature(attributes, razorpayKeySecret);
            if (!verified) {
                log.warn("Mobile test payment verification failed: orderId={}, paymentId={}", orderId, gatewayPaymentId);
            }
            return verified;
        } catch (Exception e) {
            log.error("Mobile test payment verification error: {}", e.getMessage(), e);
            return false;
        }
    }
}