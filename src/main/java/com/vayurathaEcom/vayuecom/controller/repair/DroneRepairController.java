package com.vayurathaEcom.vayuecom.controller.repair;

import com.vayurathaEcom.vayuecom.DTO.repair.RepairDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.repair.DroneRepairService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequestMapping("/api")
@RestController
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class DroneRepairController {

    private final DroneRepairService droneRepairService;
    private final UserRepository userRepository;
    private final CompanyUserRepository companyUserRepository;

    @PostMapping("/repairs")
    public ResponseEntity<ApiResponseDto<RepairRequestResponse>> createRepair(
            @Valid @RequestBody CreateRepairRequest req
    ) {
        RepairRequestResponse created = droneRepairService.createRepairRequest(req, optionalCurrentUser());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.<RepairRequestResponse>builder()
                        .success(true)
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Repair estimate request submitted")
                        .data(created)
                        .build());
    }

    @GetMapping("/repairs/my")
    public ResponseEntity<ApiResponseDto<List<RepairRequestResponse>>> myRepairs() {
        User user = optionalCurrentUser();
        Long userId = user != null ? user.getId() : null;
        return ok("My repair requests fetched", droneRepairService.listMyRepairRequests(userId));
    }

    // --- ADMIN ENDPOINTS ---

    @GetMapping("/admin/repairs/assignees")
    public ResponseEntity<ApiResponseDto<List<RepairAssigneeOption>>> listCompanyAssignees() {
        List<RepairAssigneeOption> assignees = companyUserRepository.findAllActiveOrdered().stream()
                .map(c -> new RepairAssigneeOption(c.getId(), c.getName(), c.getEmail()))
                .toList();
        return ok("Active company users fetched", assignees);
    }

    @GetMapping("/admin/repairs")
    public ResponseEntity<ApiResponseDto<List<RepairRequestResponse>>> allRepairsForAdmin(
            @RequestParam(defaultValue = "false") boolean all
    ) {
        CompanyUser currentCompanyUser = optionalCurrentCompanyUser();
        boolean canSeeAll = canSeeAllLeads(currentCompanyUser);
        return ok(
                "Repair requests fetched",
                droneRepairService.listRepairRequestsForCompanyUser(currentCompanyUser, canSeeAll)
        );
    }

    @PatchMapping("/admin/repairs/{id}/status")
    public ResponseEntity<ApiResponseDto<RepairRequestResponse>> updateRepairStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRepairStatusRequest req
    ) {
        return ok("Repair request updated", droneRepairService.updateRepairStatus(id, req));
    }

    @DeleteMapping("/admin/repairs/{id}")
    public ResponseEntity<ApiResponseDto<Void>> deleteRepair(@PathVariable Long id) {
        droneRepairService.deleteRepairRequest(id);
        return ok("Repair request deleted", null);
    }

    private User optionalCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return null;
        }
        return userRepository.findByEmail(auth.getName())
                .or(() -> userRepository.findByMobile(auth.getName()))
                .orElse(null);
    }

    private CompanyUser optionalCurrentCompanyUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return null;
        }
        return companyUserRepository.findByEmail(auth.getName()).orElse(null);
    }

    /**
     * Admins, and staff given the "view all leads" permission, see every enquiry; others see the ones
     * assigned to them. (The old ?all=true no longer widens the list: it let anyone see everything.)
     */
    private boolean canSeeAllLeads(CompanyUser user) {
        if (user == null) return true;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equalsIgnoreCase(a.getAuthority())
                        || "ROLE_SUPER_ADMIN".equalsIgnoreCase(a.getAuthority())
                        || "PERMISSION_LEADS_VIEW".equals(a.getAuthority()));
    }

    private <T> ResponseEntity<ApiResponseDto<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponseDto.<T>builder()
                .success(true)
                .statusCode(HttpStatus.OK.value())
                .message(message)
                .data(data)
                .build());
    }
}