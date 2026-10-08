package com.vayurathaEcom.vayuecom.serviceImpl;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import com.vayurathaEcom.vayuecom.DTO.request.PaymentOrderRequest;
import com.vayurathaEcom.vayuecom.DTO.request.PaymentVerifyRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.PaymentOrderResponse;
import com.vayurathaEcom.vayuecom.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final RazorpayClient razorpayClient;

    @Value("${razorpay.key-id:${RAZORPAY_KEY_ID:}}")
    private String razorpayKeyId;

    @Value("${razorpay.key-secret:${RAZORPAY_KEY_SECRET:}}")
    private String razorpayKeySecret;

    @Override
    public ApiResponseDto<?> createOrder(PaymentOrderRequest request) {

        if (request.getAmount() == null ||
                request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {

            return error(
                    400,
                    "Payment amount must be greater than zero"
            );
        }

        if (razorpayKeyId == null || razorpayKeyId.isBlank()) {
            log.error("Razorpay key ID is not configured");
            return error(
                    500,
                    "Payment configuration error"
            );
        }

        if (razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            log.error("Razorpay key secret is not configured");
            return error(
                    500,
                    "Payment configuration error"
            );
        }

        try {

            long amountInPaise = request.getAmount()
                    .setScale(2, RoundingMode.HALF_UP)
                    .movePointRight(2)
                    .longValueExact();

            JSONObject options = new JSONObject();

            options.put("amount", amountInPaise);
            options.put("currency", "INR");

            String receipt = buildReceipt(
                    request.getPaymentType(),
                    request.getReferenceId()
            );

            options.put("receipt", receipt);

            Order order = razorpayClient.orders.create(options);

            String orderId = order.get("id");

            PaymentOrderResponse response =
                    PaymentOrderResponse.builder()
                            .referenceId(request.getReferenceId())
                            .paymentType(request.getPaymentType())
                            .razorpayOrderId(orderId)
                            .keyId(razorpayKeyId)
                            .amount(amountInPaise)
                            .currency("INR")
                            .paymentStatus("PENDING")
                            .build();

            log.info(
                    "Razorpay order created: orderId={}, type={}, referenceId={}",
                    orderId,
                    request.getPaymentType(),
                    request.getReferenceId()
            );

            return success(
                    200,
                    "Razorpay order created",
                    response
            );

        } catch (Exception e) {

            log.error(
                    "Razorpay order creation failed: {}",
                    e.getMessage(),
                    e
            );

            return error(
                    500,
                    "Unable to create payment order"
            );
        }
    }

    @Override
    public ApiResponseDto<?> verifyPayment(
            PaymentVerifyRequest request
    ) {

        if (razorpayKeySecret == null ||
                razorpayKeySecret.isBlank()) {

            log.error("Razorpay key secret is not configured");

            return error(
                    500,
                    "Payment configuration error"
            );
        }

        try {

            JSONObject attributes = new JSONObject();

            attributes.put(
                    "razorpay_order_id",
                    request.getRazorpayOrderId()
            );

            attributes.put(
                    "razorpay_payment_id",
                    request.getRazorpayPaymentId()
            );

            attributes.put(
                    "razorpay_signature",
                    request.getRazorpaySignature()
            );

            boolean verified =
                    Utils.verifyPaymentSignature(
                            attributes,
                            razorpayKeySecret
                    );

            if (!verified) {

                log.warn(
                        "Razorpay payment verification failed: orderId={}, paymentId={}",
                        request.getRazorpayOrderId(),
                        request.getRazorpayPaymentId()
                );

                return error(
                        400,
                        "Payment verification failed"
                );
            }

            log.info(
                    "Razorpay payment verified successfully: orderId={}, paymentId={}, type={}, referenceId={}",
                    request.getRazorpayOrderId(),
                    request.getRazorpayPaymentId(),
                    request.getPaymentType(),
                    request.getReferenceId()
            );

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("razorpayOrderId", request.getRazorpayOrderId());
            data.put("razorpayPaymentId", request.getRazorpayPaymentId());
            data.put("paymentType", request.getPaymentType());
            data.put("referenceId", request.getReferenceId());

            return success(
                    200,
                    "Payment verified successfully",
                    data
            );

        } catch (Exception e) {

            log.error(
                    "Payment verification error: {}",
                    e.getMessage(),
                    e
            );

            return error(
                    500,
                    "Unable to verify payment"
            );
        }
    }

    private String buildReceipt(
            String paymentType,
            String referenceId
    ) {

        String type = paymentType == null
                ? "PAYMENT"
                : paymentType.toUpperCase();

        String ref = referenceId == null
                ? String.valueOf(System.currentTimeMillis())
                : referenceId;

        String receipt = type + "_" + ref;

        // Razorpay receipt has a length limitation.
        if (receipt.length() > 40) {
            receipt = receipt.substring(0, 40);
        }

        return receipt;
    }

    private ApiResponseDto<?> success(
            int status,
            String message,
            Object data
    ) {

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(status)
                .message(message)
                .data(data)
                .build();
    }

    private ApiResponseDto<?> error(
            int status,
            String message
    ) {

        return ApiResponseDto.builder()
                .success(false)
                .statusCode(status)
                .message(message)
                .data(null)
                .build();
    }
}
