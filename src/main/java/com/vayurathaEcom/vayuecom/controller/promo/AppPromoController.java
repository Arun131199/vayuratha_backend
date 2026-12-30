package com.vayurathaEcom.vayuecom.controller.promo;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.promo.AppPromo;
import com.vayurathaEcom.vayuecom.security.AccessGuard;
import com.vayurathaEcom.vayuecom.service.promo.AppPromoService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

/** Dashboard > Ads (SecurityConfig: AD_* and ADS_REPORT_VIEW), and the ad in the customer app. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AppPromoController {

    private final AppPromoService service;
    private final AccessGuard guard;

    @GetMapping("/admin/app-promos")
    public ApiResponseDto<List<AppPromoService.Item>> list() {
        return ok("Ads", service.list());
    }

    @GetMapping("/admin/app-promos/report")
    public ApiResponseDto<List<AppPromoService.ReportRow>> report(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ok("Ad report", service.report(from, to));
    }

    @PostMapping(value = "/admin/app-promos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponseDto<AppPromoService.Item> create(
            @RequestParam String title, @RequestParam(required = false) String sponsor, @RequestParam String buttonText, @RequestParam AppPromo.Target target,
            @RequestParam(required = false) String linkUrl, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate, @RequestParam(required = false) MultipartFile file) {
        return ok("Ad added", service.create(new AppPromoService.Form(title, sponsor, buttonText, target, linkUrl, startDate, endDate), file));
    }

    /** Without a file the photo or video stays as it is. */
    @PutMapping(value = "/admin/app-promos/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponseDto<AppPromoService.Item> update(
            @PathVariable Long id, @RequestParam String title, @RequestParam(required = false) String sponsor, @RequestParam String buttonText,
            @RequestParam AppPromo.Target target, @RequestParam(required = false) String linkUrl,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate, @RequestParam(required = false) MultipartFile file) {
        return ok("Ad saved", service.update(id, new AppPromoService.Form(title, sponsor, buttonText, target, linkUrl, startDate, endDate), file));
    }

    @PatchMapping("/admin/app-promos/{id}/active")
    public ApiResponseDto<AppPromoService.Item> active(@PathVariable Long id, @RequestParam boolean on) {
        return ok(on ? "Ad switched on" : "Ad switched off", service.setActive(id, on));
    }

    @DeleteMapping("/admin/app-promos/{id}")
    public ApiResponseDto<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ok("Ad deleted", null);
    }

    @GetMapping("/app-promos/trip")
    public ApiResponseDto<List<AppPromoService.AppAd>> forApp() {
        return ok("Ads", service.forApp());
    }

    @PostMapping("/app-promos/{id}/seen")
    public ApiResponseDto<Void> seen(@PathVariable Long id) {
        service.count(id, guard.requireMobileUserId(), false);
        return ok("Counted", null);
    }

    @PostMapping("/app-promos/{id}/tap")
    public ApiResponseDto<Void> tap(@PathVariable Long id) {
        service.count(id, guard.requireMobileUserId(), true);
        return ok("Counted", null);
    }

    private static <T> ApiResponseDto<T> ok(String message, T data) {
        return ApiResponseDto.<T>builder().success(true).statusCode(200).message(message).data(data).build();
    }
}
