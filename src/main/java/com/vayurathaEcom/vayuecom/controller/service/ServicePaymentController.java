package com.vayurathaEcom.vayuecom.controller.service;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.services.ServicePackage;
import com.vayurathaEcom.vayuecom.repository.services.ServicePackageRepository;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@lombok.extern.slf4j.Slf4j
@RestController
@RequestMapping("/api/v1/service-enrollments/payment")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class ServicePaymentController {
    private final ServicePackageRepository packageRepository;
    private final com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService promoCoupons;
    private final com.vayurathaEcom.vayuecom.security.AccessGuard accessGuard;

    @Value("${razorpay.key-id}")
    private String razorpayKeyId;

    @Value("${razorpay.key-secret}")
    private String razorpayKeySecret;

    @PostMapping("/create-order")
    public ResponseEntity<ApiResponseDto<?>> createOrder(@RequestBody Map<String, Object> body) {
        Long packageId;
        try {
            packageId = Long.valueOf(String.valueOf(body.get("packageId")).trim());
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(
                    ApiResponseDto.builder().success(false).statusCode(400).message("Please choose a package").build()
            );
        }
        try {
            ServicePackage pkg = packageRepository.findById(packageId).orElse(null);
            if (pkg == null || !Boolean.TRUE.equals(pkg.getActive())) {
                return ResponseEntity.badRequest().body(
                        ApiResponseDto.builder().success(false).statusCode(400).message("Invalid package").build()
                );
            }

            BigDecimal baseFare = pkg.getPrice();
            // A coupon lowers the service fare; GST is then worked out on the lower fare
            Object rawCoupon = body.get("couponCode");
            String couponCode = rawCoupon == null ? null : String.valueOf(rawCoupon).trim();
            com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.Quote promo = null;
            if (couponCode != null && !couponCode.isEmpty()) {
                try {
                    promo = promoCoupons.quote(accessGuard.mobileUserId(), couponCode,
                            com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.SERVICE, baseFare);
                } catch (org.springframework.web.server.ResponseStatusException ex) {
                    int status = ex.getStatusCode().value();
                    return ResponseEntity.status(status).body(ApiResponseDto.builder().success(false).statusCode(status)
                            .message(ex.getReason() != null ? ex.getReason() : "Invalid coupon").build());
                }
                baseFare = promo.finalAmount();
            }
            BigDecimal gst = baseFare.multiply(new BigDecimal("0.18")).setScale(0, RoundingMode.HALF_UP);
            BigDecimal totalInr = baseFare.add(gst);
            long amountPaise = totalInr.multiply(new BigDecimal("100")).longValue();

            RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
            JSONObject options = new JSONObject();
            options.put("amount", amountPaise);
            options.put("currency", "INR");
            options.put("receipt", "srv_pkg_" + packageId + "_" + System.currentTimeMillis());

            Order order = client.orders.create(options);
            if (promo != null) {
                promoCoupons.reserve(promo, accessGuard.mobileUserId(), null, order.get("id"));
            }

            return ResponseEntity.ok(ApiResponseDto.builder()
                    .success(true)
                    .statusCode(200)
                    .message("Razorpay order created")
                    .data(Map.of(
                            "orderId", order.get("id"),
                            "amount", amountPaise,
                            "currency", "INR",
                            "keyId", razorpayKeyId,
                            "totalInr", totalInr,
                            "discountInr", promo == null ? BigDecimal.ZERO : promo.discount()
                    ))
                    .build());
        } catch (Exception e) {
            log.error("Razorpay order creation failed", e);
            // the payment gateway failed, not this server: 502
            return ResponseEntity.status(502).body(
                    ApiResponseDto.builder().success(false).statusCode(502).message("We could not start the payment. Please try again").build()
            );
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<ApiResponseDto<?>> verifySignature(@RequestBody Map<String, String> payload) {
        try {
            String orderId = payload.get("razorpayOrderId");
            String paymentId = payload.get("razorpayPaymentId");
            String signature = payload.get("razorpaySignature");

            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", orderId);
            attributes.put("razorpay_payment_id", paymentId);
            attributes.put("razorpay_signature", signature);

            boolean valid = Utils.verifyPaymentSignature(attributes, razorpayKeySecret);
            if (!valid) {
                return ResponseEntity.badRequest().body(
                        ApiResponseDto.builder().success(false).statusCode(400).message("We could not verify your payment. If money was deducted, please contact support").build()
                );
            }

            promoCoupons.markPaid(orderId, paymentId, null);
            return ResponseEntity.ok(ApiResponseDto.builder()
                    .success(true)
                    .statusCode(200)
                    .message("Payment verified")
                    .data(Map.of("paymentReference", paymentId))
                    .build());
        } catch (Exception e) {
            log.error("Payment verification failed", e);
            return ResponseEntity.badRequest().body(
                    ApiResponseDto.builder().success(false).statusCode(400).message("We could not verify your payment. If money was deducted, please contact support").build()
            );
        }
    }
}
