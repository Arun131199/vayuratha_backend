package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.UserAddressRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.UserAddressService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users/{userId}/address")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class UserAddressController {
    private final UserAddressService addressService;

    //create a new address
    @PostMapping
    public ResponseEntity<ApiResponseDto<?>> addAddress(
            @PathVariable Long userId,
            @Valid @RequestBody UserAddressRequest request
            ){
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(addressService.addAddress(userId, request));
    }

    //get all address for the user
    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll(@PathVariable Long userId) {
        return ResponseEntity.ok(addressService.getUserAddresses(userId));
    }

    //get particular address
    @GetMapping("/{addressId}")
    public ResponseEntity<ApiResponseDto<?>> getById(@PathVariable Long userId, @PathVariable Long addressId) {
        return ResponseEntity.ok(addressService.getAddressById(userId, addressId));
    }

    //get default address
    @GetMapping("/default")
    public ResponseEntity<ApiResponseDto<?>> getDefaultAddress(@PathVariable Long userId) {
        return ResponseEntity.ok(addressService.getDefaultAddress(
                        userId));
    }

    //update address
    @PutMapping("/{addressId}")
    public ResponseEntity<ApiResponseDto<?>> update(
            @PathVariable Long userId,
            @PathVariable Long addressId,
            @Valid @RequestBody
            UserAddressRequest request
    ) {

        return ResponseEntity.ok(addressService.updateAddress(userId, addressId, request));
    }

    //set the default address
    @PatchMapping("/{addressId}/default")
    public ResponseEntity<ApiResponseDto<?>> setDefault(
            @PathVariable Long userId,
            @PathVariable Long addressId
    ) {
        return ResponseEntity.ok(addressService.setDefaultAddress(userId, addressId));
    }

    //delete particular address
    @DeleteMapping("/{addressId}")
    public ResponseEntity<ApiResponseDto<?>> delete(
            @PathVariable Long userId,
            @PathVariable Long addressId
    ) {
        return ResponseEntity.ok(addressService.deleteAddress(userId, addressId));
    }
}
