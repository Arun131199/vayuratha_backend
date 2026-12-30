package com.vayurathaEcom.vayuecom.service.repair;

import com.vayurathaEcom.vayuecom.DTO.repair.RepairDtos.*;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enitity.repairs.DroneRepairRequest;
import com.vayurathaEcom.vayuecom.enums.repair.RepairStatus;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.repair.DroneRepairRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DroneRepairService {

    private final DroneRepairRequestRepository repairRepository;
    private final CompanyUserRepository companyUserRepository;

    @Transactional
    public RepairRequestResponse createRepairRequest(CreateRepairRequest req, User currentUser) {
        String cleanDesc = trimOrNull(req.description());
        if (cleanDesc != null && cleanDesc.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description must be 500 characters or fewer");
        }

        DroneRepairRequest entity = DroneRepairRequest.builder()
                .userId(currentUser != null ? currentUser.getId() : null)
                .customerName(currentUser != null ? currentUser.getName() : null)
                .customerEmail(currentUser != null ? currentUser.getEmail() : null)
                .customerMobile(currentUser != null ? currentUser.getMobile() : null)
                .droneModel(req.droneModel().trim())
                .problemType(req.problemType().trim())
                .description(cleanDesc)
                .serviceMethod(req.serviceMethod().trim())
                .status(RepairStatus.PENDING)
                .build();

        return toResponse(repairRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> listMyRepairRequests(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return repairRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> listRepairRequestsForCompanyUser(CompanyUser currentAdmin, boolean showAll) {
        if (showAll || currentAdmin == null) {
            return repairRepository.findAllByOrderByCreatedAtDesc().stream()
                    .map(this::toResponse)
                    .toList();
        }
        return repairRepository.findByAssignedToUserIdOrderByCreatedAtDesc(currentAdmin.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RepairRequestResponse updateRepairStatus(Long id, UpdateRepairStatusRequest req) {
        DroneRepairRequest entity = repairRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repair request not found"));

        if (req.status() != null) {
            com.vayurathaEcom.vayuecom.util.StatusRules.check(com.vayurathaEcom.vayuecom.util.StatusRules.REPAIR, entity.getStatus(), req.status());
            entity.setStatus(req.status());
        }
        if (req.estimatedCost() != null) {
            entity.setEstimatedCost(req.estimatedCost());
        }
        if (req.adminRemarks() != null) {
            entity.setAdminRemarks(trimOrNull(req.adminRemarks()));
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

            if (req.status() == null && entity.getStatus() == RepairStatus.PENDING) {
                entity.setStatus(RepairStatus.IN_PROGRESS);
            }
        }

        return toResponse(repairRepository.save(entity));
    }

    @Transactional
    public void deleteRepairRequest(Long id) {
        if (!repairRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Repair request not found");
        }
        repairRepository.deleteById(id);
    }

    private String trimOrNull(String val) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private RepairRequestResponse toResponse(DroneRepairRequest r) {
        return new RepairRequestResponse(
                r.getId(),
                r.getUserId(),
                r.getCustomerName(),
                r.getCustomerEmail(),
                r.getCustomerMobile(),
                r.getDroneModel(),
                r.getProblemType(),
                r.getDescription(),
                r.getServiceMethod(),
                r.getStatus(),
                r.getEstimatedCost(),
                r.getAdminRemarks(),
                r.getAssignedToUserId(),
                r.getAssignedToName(),
                r.getAssignedToEmail(),
                r.getAssignedAt(),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }
}