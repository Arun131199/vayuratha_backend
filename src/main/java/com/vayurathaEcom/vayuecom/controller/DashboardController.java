package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.DashboardInsights;
import com.vayurathaEcom.vayuecom.service.DashboardService;
import com.vayurathaEcom.vayuecom.serviceImpl.DashboardInsightsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;
    private final DashboardInsightsService insightsService;

    @GetMapping("/overview")
    public Object getOverview() {
        return dashboardService.getDashboardOverview();
    }

    @GetMapping("/insights")
    public ApiResponseDto<DashboardInsights> getInsights() {
        return ApiResponseDto.<DashboardInsights>builder()
                .success(true)
                .statusCode(200)
                .message("Dashboard insights fetched successfully")
                .data(insightsService.load())
                .build();
    }

    /** Sales and counts between two dates (yyyy-MM-dd), both included. */
    @GetMapping("/insights/period")
    public ApiResponseDto<DashboardInsights.Period> getPeriod(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponseDto.<DashboardInsights.Period>builder()
                .success(true)
                .statusCode(200)
                .message("Dashboard period fetched successfully")
                .data(insightsService.period(from, to))
                .build();
    }
}