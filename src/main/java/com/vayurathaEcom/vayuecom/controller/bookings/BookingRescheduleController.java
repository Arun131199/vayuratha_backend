package com.vayurathaEcom.vayuecom.controller.bookings;

import com.vayurathaEcom.vayuecom.DTO.booking.BookingRescheduleDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceReschedule;
import com.vayurathaEcom.vayuecom.service.booking.BookingRescheduleService;
import com.vayurathaEcom.vayuecom.service.pilot.BookingTrackingService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class BookingRescheduleController {
    private final BookingRescheduleService rescheduleService;
    private final BookingTrackingService trackingService;

    @GetMapping("/service-enrollments/{id}/reschedule")
    public ResponseEntity<ApiResponseDto<RescheduleOptions>> options(HttpServletRequest request, @PathVariable Long id) {
        return ok("Reschedule options", rescheduleService.options(trackingService.customerEmail(request), id));
    }

    /** Free change. */
    @PostMapping("/service-enrollments/{id}/reschedule")
    public ResponseEntity<ApiResponseDto<RescheduleResult>> reschedule(HttpServletRequest request, @PathVariable Long id,
                                                                       @RequestBody RescheduleRequest body) {
        RescheduleResult r = rescheduleService.rescheduleFree(trackingService.customerEmail(request), id, body);
        return ok(r.message(), r);
    }

    /** Change with a fee, step 1: start the payment. */
    @PostMapping("/service-enrollments/{id}/reschedule/payment-order")
    public ResponseEntity<ApiResponseDto<PaymentOrder>> paymentOrder(HttpServletRequest request, @PathVariable Long id,
                                                                     @RequestBody RescheduleRequest body) {
        return ok("Payment order created", rescheduleService.createPaymentOrder(trackingService.customerEmail(request), id, body));
    }

    /** Change with a fee, step 2: the customer has paid. */
    @PostMapping("/service-enrollments/{id}/reschedule/confirm")
    public ResponseEntity<ApiResponseDto<RescheduleResult>> confirm(HttpServletRequest request, @PathVariable Long id,
                                                                    @RequestBody ConfirmRequest body) {
        RescheduleResult r = rescheduleService.confirmPaid(trackingService.customerEmail(request), id, body.razorpayOrderId());
        return ok(r.message(), r);
    }

    @GetMapping("/admin/service-enrollments/{id}/reschedule")
    public ResponseEntity<ApiResponseDto<RescheduleOptions>> adminOptions(@PathVariable Long id) {
        return ok("Reschedule options", rescheduleService.adminOptions(id));
    }

    @PostMapping("/admin/service-enrollments/{id}/reschedule")
    public ResponseEntity<ApiResponseDto<RescheduleResult>> adminReschedule(Authentication auth, @PathVariable Long id,
                                                                            @RequestBody RescheduleRequest body) {
        RescheduleResult r = rescheduleService.rescheduleByAdmin(auth.getName(), id, body);
        return ok(r.message(), r);
    }

    @GetMapping("/admin/service-enrollments/{id}/reschedule/history")
    public ResponseEntity<ApiResponseDto<List<ServiceReschedule>>> history(@PathVariable Long id) {
        return ok("Reschedule history", rescheduleService.history(id));
    }

    @PostMapping("/admin/service-enrollments/{id}/reschedule/{rescheduleId}/refund-retry")
    public ResponseEntity<ApiResponseDto<List<ServiceReschedule>>> retryRefund(@PathVariable Long id, @PathVariable Long rescheduleId) {
        rescheduleService.retryRefund(id, rescheduleId);
        return ok("Refund tried again", rescheduleService.history(id));
    }

    private static <T> ResponseEntity<ApiResponseDto<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponseDto.<T>builder().success(true).statusCode(200).message(message).data(data).build());
    }
}
