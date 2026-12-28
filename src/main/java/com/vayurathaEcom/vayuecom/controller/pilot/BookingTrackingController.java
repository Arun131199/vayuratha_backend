package com.vayurathaEcom.vayuecom.controller.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;

import com.vayurathaEcom.vayuecom.service.pilot.BookingTrackingService;
import com.vayurathaEcom.vayuecom.service.pilot.JobReviewService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static com.vayurathaEcom.vayuecom.controller.pilot.PilotController.ok;

@RestController
@RequestMapping("/api/v1/service-enrollments")
@RequiredArgsConstructor
public class BookingTrackingController {

    private final BookingTrackingService trackingService;
    private final JobReviewService reviewService;
    private final com.vayurathaEcom.vayuecom.service.booking.BookingSlots bookingSlots;

    @GetMapping("/slots")
    public ResponseEntity<ApiResponseDto<java.util.List<String>>> slots() {
        return ok("Booking times", bookingSlots.times());
    }

    @GetMapping("/{id}/tracking")
    public ResponseEntity<ApiResponseDto<BookingTracking>> tracking(HttpServletRequest request, @PathVariable Long id) {
        return ok("Tracking", trackingService.track(request, id));
    }

    @GetMapping("/{id}/photos")
    public ResponseEntity<ApiResponseDto<java.util.List<JobPhoto>>> photos(HttpServletRequest request, @PathVariable Long id) {
        return ok("Work photos", trackingService.photos(request, id));
    }

    @GetMapping("/{id}/review")
    public ResponseEntity<ApiResponseDto<ReviewForm>> reviewForm(HttpServletRequest request, @PathVariable Long id) {
        return ok("Review", reviewService.customerForm(trackingService.customerEmail(request), id));
    }

    @PostMapping("/{id}/review")
    public ResponseEntity<ApiResponseDto<ReviewForm>> submitReview(HttpServletRequest request, @PathVariable Long id, @RequestBody ReviewRequest body) {
        return ok("Thanks for your review", reviewService.customerSubmit(trackingService.customerEmail(request), id, body));
    }
}

