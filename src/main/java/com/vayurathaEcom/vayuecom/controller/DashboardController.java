package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/overview")
    public Object getOverview() {
        return dashboardService.getDashboardOverview();
    }
}