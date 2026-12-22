package com.vayurathaEcom.vayuecom.controller.business;

import com.vayurathaEcom.vayuecom.DTO.businessHub.BusinessEnquiryDtos.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.businessHub.BusinessEnquiryService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class BusinessEnquiryController {
    private final BusinessEnquiryService businessEnquiryService;
    private final UserRepository userRepository;
    private final CompanyUserRepository companyUserRepository;

    @PostMapping("/business-enquiries")
    public ResponseEntity<ApiResponseDto<BusinessEnquiryResponse>> createEnquiry(@Valid @RequestBody CreateBusinessEnquiryRequest req) {
        BusinessEnquiryResponse created = businessEnquiryService.createEnquiry(req, optionalCurrentUser());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.<BusinessEnquiryResponse>builder()
                        .success(true)
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Business enquiry submitted successfully")
                        .data(created)
                        .build());
    }

    @GetMapping("/business-enquiries/my")
    public ResponseEntity<ApiResponseDto<List<BusinessEnquiryResponse>>> myEnquiries() {
        User user = optionalCurrentUser();
        Long userId = user != null ? user.getId() : null;
        return ok("My business enquiries fetched", businessEnquiryService.listMyEnquiry(userId));
    }


    // --- ADMIN ENDPOINTS ---

    @PatchMapping("/admin/business-enquiries/{id}")
    public ResponseEntity<ApiResponseDto<BusinessEnquiryResponse>> updateEnquiry(
            @PathVariable Long id,
            @Valid @RequestBody UpdateBusinessEnquiryRequest req
    ) {
        return ok("Business enquiry updated", businessEnquiryService.updateEnquiry(id, req));
    }

    @DeleteMapping("/admin/business-enquiries/{id}")
    public ResponseEntity<ApiResponseDto<Void>> deleteEnquiry(@PathVariable Long id) {
        businessEnquiryService.deleteEnquiry(id);
        return ok("Business enquiry deleted", null);
    }

    @GetMapping("/admin/business-enquiries/assignees")
    public ResponseEntity<ApiResponseDto<List<AssigneeOption>>> listCompanyAssignees() {
        List<AssigneeOption> assignees = companyUserRepository.findAllActiveOrdered().stream()
                .map(c -> new AssigneeOption(c.getId(), c.getName(), c.getEmail()))
                .toList();
        return ok("Active company users fetched", assignees);
    }

    @GetMapping("/admin/business-enquiries")
    public ResponseEntity<ApiResponseDto<List<BusinessEnquiryResponse>>> allEnquiriesForAdmin(
            @RequestParam(defaultValue = "false") boolean all
    ) {
        CompanyUser currentCompanyUser = optionalCurrentCompanyUser();
        boolean canSeeAll = canSeeAllLeads(currentCompanyUser);
        return ok(
                "Business enquiries fetched",
                businessEnquiryService.listEnquiriesForCompanyUser(currentCompanyUser, canSeeAll)
        );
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

    private User optionalCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return null;
        }
        return userRepository.findByEmail(auth.getName())
                .or(() -> userRepository.findByMobile(auth.getName()))
                .orElse(null);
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
