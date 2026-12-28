package com.vayurathaEcom.vayuecom.controller.events;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.events.AppConfig;
import com.vayurathaEcom.vayuecom.repository.events.AppConfigRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/** Dashboard > Web Settings > App update: the oldest build of each app that may still be used. The apps read it from /app-config. */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/app-versions")
@RequiredArgsConstructor
public class AppVersionController {

    private final AppConfigRepository repository;

    /** Play Console version codes. 0 turns the check off. */
    public record AppVersions(
            @NotNull @PositiveOrZero @Max(1_000_000) Integer minCustomerBuild,
            @NotNull @PositiveOrZero @Max(1_000_000) Integer minPilotBuild) {}

    @GetMapping
    public ApiResponseDto<AppVersions> get() {
        return ok("App versions", view(config()));
    }

    @PutMapping
    public ApiResponseDto<AppVersions> save(@Valid @RequestBody AppVersions body) {
        AppConfig cfg = config();
        cfg.setMinCustomerBuild(body.minCustomerBuild());
        cfg.setMinPilotBuild(body.minPilotBuild());
        log.info("Minimum app builds set: customer={} pilot={}", body.minCustomerBuild(), body.minPilotBuild());
        return ok("App versions saved", view(repository.save(cfg)));
    }

    private AppConfig config() {
        return repository.findFirstByOrderByIdAsc().orElseGet(() -> AppConfig.builder().build());
    }

    private static AppVersions view(AppConfig c) {
        return new AppVersions(c.getMinCustomerBuild() == null ? 0 : c.getMinCustomerBuild(),
                c.getMinPilotBuild() == null ? 0 : c.getMinPilotBuild());
    }

    private static ApiResponseDto<AppVersions> ok(String message, AppVersions data) {
        return ApiResponseDto.<AppVersions>builder().success(true).statusCode(200).message(message).data(data).build();
    }
}
