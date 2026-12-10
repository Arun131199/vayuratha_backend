package com.vayurathaEcom.vayuecom.controller.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.pilot.PilotService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/pilots")
@RequiredArgsConstructor
public class PilotController {

    private final PilotService pilotService;

    @GetMapping("/discover")
    public ResponseEntity<ApiResponseDto<List<DiscoverServiceSection>>> discover(
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Integer radiusKm,
            @RequestParam(defaultValue = "false") boolean onlineOnly) {
        return ok("Pilots near you", pilotService.discover(lat, lng, radiusKm, onlineOnly));
    }

    @GetMapping("/discover/services/{serviceId}")
    public ResponseEntity<ApiResponseDto<List<PilotCardDto>>> pilotsForService(
            @PathVariable Long serviceId,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Integer radiusKm,
            @RequestParam(defaultValue = "false") boolean onlineOnly) {
        return ok("Pilots for service", pilotService.pilotsForService(serviceId, lat, lng, radiusKm, onlineOnly));
    }

    @GetMapping("/profile/{pilotId}")
    public ResponseEntity<ApiResponseDto<PilotCardDto>> publicProfile(
            @PathVariable Long pilotId,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng) {
        return ok("Pilot profile", pilotService.publicProfile(pilotId, lat, lng));
    }

    public static <T> ResponseEntity<ApiResponseDto<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponseDto.<T>builder()
                .success(true).statusCode(200).message(message).data(data).build());
    }
}

