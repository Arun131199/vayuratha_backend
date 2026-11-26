package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/mobile-users")
@RequiredArgsConstructor
public class AdminUserController {
    private final UserRepository userRepository;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponseDto<?>> getMobileUsers(){
        List<User> users = userRepository.findAll();

        List<?> result=users.stream().map(user -> Map.of(
                "id", user.getId(),
                "name", user.getName(),
                "email", user.getEmail(),
                "mobile", user.getMobile(),
                "profileImage",
                user.getProfileImage() != null
                        ? user.getProfileImage() : "",
                "referralCode",
                user.getReferralCode() != null
                        ? user.getReferralCode() : "",
                "referralCount",
                userRepository.countByReferredBy_Id(user.getId()),
                "active",
                Boolean.TRUE.equals(user.getActive()),
                "createdAt", user.getCreatedAt().toString()
        )).toList();
        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message("Mobile app users fetched successfully")
                        .data(result)
                        .build()
        );
    }


    @GetMapping("/{userId}/referrals")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponseDto<?>> getUserReferrals( @PathVariable Long userId) {
        List<User> referrals =userRepository.findByReferredBy_Id(userId);
        List<?> result = referrals.stream()
                .map(user -> java.util.Map.of(
                        "id", user.getId(),
                        "name", user.getName(),
                        "email", user.getEmail(),
                        "mobile", user.getMobile(),
                        "referralCode", user.getReferralCode(),
                        "registeredAt", user.getCreatedAt().toString()
                ))
                .toList();

        return ResponseEntity.ok(
                ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message("Referred users fetched successfully")
                        .data(result)
                        .build()
        );
    }

}
