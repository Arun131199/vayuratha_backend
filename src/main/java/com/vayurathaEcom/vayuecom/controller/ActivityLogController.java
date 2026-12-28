package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.activity.ActivityLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** Dashboard > Activity Log: who changed what. Read only; SecurityConfig: COMPANY_USER_READ. */
@RestController
@RequestMapping("/api/v1/admin/activity-log")
@RequiredArgsConstructor
public class ActivityLogController {

    private final ActivityLogService service;

    @GetMapping
    public ApiResponseDto<ActivityLogService.ActivityPage> list(
            @RequestParam(required = false) Long staffId, @RequestParam(required = false) String module, @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return ApiResponseDto.<ActivityLogService.ActivityPage>builder().success(true).statusCode(200).message("Activity log")
                .data(service.find(staffId, module, search, from, to, page, size)).build();
    }
}
