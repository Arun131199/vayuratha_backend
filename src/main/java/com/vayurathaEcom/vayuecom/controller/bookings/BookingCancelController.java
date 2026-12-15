package com.vayurathaEcom.vayuecom.controller.bookings;

import com.vayurathaEcom.vayuecom.DTO.booking.BookingCancelDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.booking.BookingCancelService;
import com.vayurathaEcom.vayuecom.service.pilot.BookingTrackingService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class BookingCancelController {
    private final BookingCancelService cancelService;
    private final BookingTrackingService trackingService;

    @GetMapping("/service-enrollments/{id}/cancel-preview")
    public ResponseEntity<ApiResponseDto<CancelPreview>> preview(
            HttpServletRequest request,@PathVariable Long id
    ){
        return ok("Cancel preview", cancelService.preview(trackingService.customerEmail(request), id));
    }

    @PostMapping("/service-enrollments/{id}/cancel")
    public ResponseEntity<ApiResponseDto<CancelResult>> cancel(HttpServletRequest request, @PathVariable Long id,
                                                               @RequestBody CancelRequest body) {
        CancelResult r = cancelService.cancelByCustomer(trackingService.customerEmail(request), id, body);
        return ok(r.message(), r);
    }

    @PostMapping("/admin/service-enrollments/{id}/refund-retry")
    public ResponseEntity<ApiResponseDto<CancelResult>> retryRefund(@PathVariable Long id) {
        CancelResult r = cancelService.retryRefund(id);
        return ok(r.message(), r);
    }

    private static <T> ResponseEntity<ApiResponseDto<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponseDto.<T>builder()
                .success(true)
                .statusCode(HttpStatus.OK.value())
                .message(message)
                .data(data)
                .build());
    }
}
