package com.vayurathaEcom.vayuecom.controller.events;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.events.AppConfig;
import com.vayurathaEcom.vayuecom.repository.events.AppConfigRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** Dashboard > Courses > Company address. The app reads it from /app-config. */
@RestController
@RequestMapping("/api/v1/admin/company-address")
@RequiredArgsConstructor
public class CompanyAddressController {

    private final AppConfigRepository repository;

    public record Address(@NotBlank(message = "Enter the company address")
                          @Size(max = 300, message = "The address can have 300 letters at most") String address) {}

    @PutMapping
    public ApiResponseDto<Address> save(@Valid @RequestBody Address body) {
        AppConfig cfg = repository.findFirstByOrderByIdAsc().orElseGet(() -> AppConfig.builder().build());
        cfg.setCompanyAddress(body.address().strip());
        repository.save(cfg);
        return ApiResponseDto.<Address>builder().success(true).statusCode(200).message("Company address saved")
                .data(new Address(cfg.getCompanyAddress())).build();
    }
}
