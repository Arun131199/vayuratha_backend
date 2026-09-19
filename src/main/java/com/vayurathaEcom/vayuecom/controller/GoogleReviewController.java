package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.service.GoogleReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reviews")
@RequiredArgsConstructor
public class GoogleReviewController {

    private final GoogleReviewService googleReviewService;

    @GetMapping("/google")
    public Object getGoogleReviews() {
        return googleReviewService.getReviews();
    }
}