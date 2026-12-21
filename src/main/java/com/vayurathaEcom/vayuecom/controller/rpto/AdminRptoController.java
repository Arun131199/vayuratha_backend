package com.vayurathaEcom.vayuecom.controller.rpto;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.rpto.RptoDtos.RptoRequest;
import com.vayurathaEcom.vayuecom.service.rpto.MapLinkService;
import com.vayurathaEcom.vayuecom.service.rpto.RptoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

/** Staff: the training centres shown in the app. Uses the RPC permissions of the other /api/admin/rpc pages. */
@RestController
@RequestMapping("/api/admin/rpc/rptos")
@RequiredArgsConstructor
public class AdminRptoController {

    private final RptoService service;
    private final MapLinkService mapLinks;
    private final ObjectMapper objectMapper;

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> list() {
        return send(200, "RPTOs", service.all());
    }

    /** The place behind a Google Maps link, for the map preview on the form. */
    @GetMapping("/map-location")
    public ResponseEntity<ApiResponseDto<?>> mapLocation(@RequestParam String url) {
        return send(200, "Place found", mapLinks.resolve(url));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> create(@RequestPart("data") String data,
                                                    @RequestPart(value = "image", required = false) MultipartFile image) {
        return send(201, "RPTO added", service.create(parse(data), image));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> update(@PathVariable Long id, @RequestPart("data") String data,
                                                    @RequestPart(value = "image", required = false) MultipartFile image) {
        return send(200, "RPTO updated", service.update(id, parse(data), image));
    }

    @PatchMapping("/{id}/active")
    public ResponseEntity<ApiResponseDto<?>> active(@PathVariable Long id, @RequestParam boolean active) {
        return send(200, active ? "RPTO is now active" : "RPTO is now inactive", service.setActive(id, active));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> delete(@PathVariable Long id) {
        service.delete(id);
        return send(200, "RPTO deleted", null);
    }

    private RptoRequest parse(String data) {
        try {
            return objectMapper.readValue(data, RptoRequest.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Some details are not valid. Please check and try again");
        }
    }

    private static ResponseEntity<ApiResponseDto<?>> send(int status, String message, Object data) {
        return ResponseEntity.status(status).body(ApiResponseDto.builder()
                .success(true).statusCode(status).message(message).data(data).build());
    }
}
