package com.vayurathaEcom.vayuecom.service.businessHub;
import com.vayurathaEcom.vayuecom.DTO.businessHub.BusinessEnquiryDtos.*;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enitity.businessHub.BusinessEnquiry;
import com.vayurathaEcom.vayuecom.enums.businessHub.BusinessEnquiryStatus;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.businessHub.BusinessEnquiryRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BusinessEnquiryService {
    private final BusinessEnquiryRepository enquiryRepository;
    private final CompanyUserRepository companyUserRepository;

    @Transactional
    public BusinessEnquiryResponse createEnquiry(CreateBusinessEnquiryRequest req, User currentUser){
        BusinessEnquiry enquiry = BusinessEnquiry.builder()
                .userId(currentUser!=null?currentUser.getId():null)
                .contactEmail(currentUser!=null?currentUser.getEmail():null)
                .contactMobile(currentUser!=null?currentUser.getMobile():null)
                .contactName(currentUser!=null?currentUser.getName():null)
                .serviceType(req.serviceType().trim())
                .requirement(req.requirement().trim())
                .organisation(req.organisation().trim())
                .status(BusinessEnquiryStatus.NEW)
                .build();

        return toResponse(enquiryRepository.save(enquiry));
    }

    @Transactional(readOnly = true)
    public List<BusinessEnquiryResponse> listMyEnquiry(Long userId){
        if(userId==null){
            return List.of();
        }
        return enquiryRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly=true)
    public List<BusinessEnquiryResponse> listAllEnquiriesForAdmin(){
        return enquiryRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public BusinessEnquiryResponse updateEnquiry(Long id, UpdateBusinessEnquiryRequest req) {
        BusinessEnquiry entity = enquiryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Business enquiry not found"));

        if (req.status() != null) {
            entity.setStatus(req.status());
        }

        if (req.adminNotes() != null) {
            String trimmed = req.adminNotes().trim();
            entity.setAdminNotes(trimmed.isEmpty() ? null : trimmed);
        }

        if (req.assignedToUserId() != null) {
            CompanyUser assignee = companyUserRepository.findById(req.assignedToUserId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Company user not found"));

            if (Boolean.FALSE.equals(assignee.getActive())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot assign to an inactive company user");
            }

            entity.setAssignedToUserId(assignee.getId());
            entity.setAssignedToName(assignee.getName());
            entity.setAssignedToEmail(assignee.getEmail());
            entity.setAssignedAt(LocalDateTime.now());

            if (req.status() == null && entity.getStatus() == BusinessEnquiryStatus.NEW) {
                entity.setStatus(BusinessEnquiryStatus.IN_REVIEW);
            }
        }

        return toResponse(enquiryRepository.save(entity));
    }

    @Transactional
    public void deleteEnquiry(Long id) {
        if (!enquiryRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Business enquiry not found");
        }
        enquiryRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<BusinessEnquiryResponse> listEnquiriesForCompanyUser(CompanyUser currentAdmin, boolean showAll) {
        if (showAll || currentAdmin == null) {
            return enquiryRepository.findAllByOrderByCreatedAtDesc().stream()
                    .map(this::toResponse)
                    .toList();
        }
        return enquiryRepository.findByAssignedToUserIdOrderByCreatedAtDesc(currentAdmin.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

        private BusinessEnquiryResponse toResponse(BusinessEnquiry e) {
            return new BusinessEnquiryResponse(
                    e.getId(),
                    e.getUserId(),
                    e.getContactName(),
                    e.getContactEmail(),
                    e.getContactMobile(),
                    e.getServiceType(),
                    e.getOrganisation(),
                    e.getRequirement(),
                    e.getStatus(),
                    e.getAdminNotes(),
                    e.getAssignedToUserId(),
                    e.getAssignedToName(),
                    e.getAssignedToEmail(),
                    e.getAssignedAt(),
                    e.getCreatedAt(),
                    e.getUpdatedAt()
            );
        }

}
