package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.serviceImpl.NewWorkFeedService;
import com.vayurathaEcom.vayuecom.serviceImpl.SalesReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** The bell and the sales report. SecurityConfig: any staff for the bell, which shows only the modules they can read; SALES_REPORT_VIEW for the report. */
@RestController
@RequiredArgsConstructor
public class DashboardReportController {

    private final NewWorkFeedService feed;
    private final SalesReportService report;

    @GetMapping("/api/v1/admin/new-work")
    public ApiResponseDto<List<NewWorkFeedService.NewWork>> newWork() {
        return ApiResponseDto.<List<NewWorkFeedService.NewWork>>builder().success(true).statusCode(200).message("New work").data(feed.latest()).build();
    }

    @GetMapping("/api/v1/dashboard/sales-report")
    public ApiResponseDto<SalesReportService.Summary> summary(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponseDto.<SalesReportService.Summary>builder().success(true).statusCode(200).message("Sales report").data(report.summary(from, to)).build();
    }

    @GetMapping("/api/v1/dashboard/sales-report/excel")
    public ResponseEntity<byte[]> excel(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=sales_" + from + "_" + to + ".xlsx")
                .header(HttpHeaders.CONTENT_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .body(report.excel(from, to));
    }
}
