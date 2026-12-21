package com.vayurathaEcom.vayuecom.controller.events;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.events.EventService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Public app settings. The customer app reads this to decide whether to show the Events tab. */
@RestController
@RequestMapping("/api/v1/app-config")
@RequiredArgsConstructor
public class AppConfigController {
    private final EventService eventService;

    @GetMapping
    public ApiResponseDto<Map<String, Object>> getConfig() {
        return ApiResponseDto.<Map<String, Object>>builder()
                .success(true).statusCode(200).message("Config fetched")
                .data(eventService.getPublicConfig())
                .build();
    }
}
