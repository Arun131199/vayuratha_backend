package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.AddRemarkRequest;
import com.vayurathaEcom.vayuecom.DTO.request.AssignLeadRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.LeadAssignmentResponse;
import com.vayurathaEcom.vayuecom.DTO.response.LeadRemarkResponse;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.LeadAssignment;
import com.vayurathaEcom.vayuecom.enitity.LeadRemark;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.LeadAssignmentRepository;
import com.vayurathaEcom.vayuecom.repository.LeadRemarkRepository;
import com.vayurathaEcom.vayuecom.service.LeadAssignmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeadAssignmentServiceImpl implements LeadAssignmentService {

    private final LeadAssignmentRepository assignmentRepository;
    private final LeadRemarkRepository remarkRepository;
    private final CompanyUserRepository companyUserRepository;

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ApiResponseDto<?> assignLead(LeadType leadType, Long entityId, AssignLeadRequest request) {
        CompanyUser employee = companyUserRepository.findById(request.getEmployeeId()).orElse(null);
        if (employee == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Employee not found").build();
        }

        LeadAssignment assignment = assignmentRepository.findByLeadTypeAndEntityId(leadType, entityId)
                .orElse(LeadAssignment.builder().leadType(leadType).entityId(entityId).build());

        assignment.setAssignedTo(employee);
        assignment.setAssignedAt(LocalDateTime.now());
        assignmentRepository.save(assignment);

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Lead assigned to " + employee.getName() + " successfully")
                .data(toAssignmentResponse(assignment))
                .build();
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ApiResponseDto<?> addRemark(LeadType leadType, Long entityId, AddRemarkRequest request, String currentUserEmail) {
        CompanyUser employee = companyUserRepository.findByEmail(currentUserEmail).orElse(null);
        if (employee == null) {
            return ApiResponseDto.builder().success(false).statusCode(403).message("Company user not found for this token").build();
        }

        LeadRemark remark = LeadRemark.builder()
                .leadType(leadType)
                .entityId(entityId)
                .addedBy(employee)
                .remark(request.getRemark())
                .build();

        remarkRepository.save(remark);

        return ApiResponseDto.builder()
                .success(true).statusCode(201)
                .message("Remark added successfully")
                .data(toRemarkResponse(remark))
                .build();
    }

    @Override
    public ApiResponseDto<?> getRemarks(LeadType leadType, Long entityId) {
        List<LeadRemarkResponse> remarks = remarkRepository.findByLeadTypeAndEntityIdOrderByCreatedAtDesc(leadType, entityId)
                .stream().map(this::toRemarkResponse).toList();

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Remarks fetched successfully")
                .data(remarks)
                .build();
    }

    @Override
    public ApiResponseDto<?> getAssignment(LeadType leadType, Long entityId) {
        LeadAssignment assignment = assignmentRepository.findByLeadTypeAndEntityId(leadType, entityId).orElse(null);

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message(assignment != null ? "Assignment found" : "Not assigned")
                .data(assignment != null ? toAssignmentResponse(assignment) : null)
                .build();
    }

    @Override
    public ApiResponseDto<?> getAllAssignments(LeadType leadType) {
        List<LeadAssignmentResponse> assignments = assignmentRepository.findByLeadType(leadType)
                .stream().map(this::toAssignmentResponse).toList();

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Assignments fetched successfully")
                .data(assignments)
                .build();
    }

    @Override
    public ApiResponseDto<?> getMyAssignedLeadIds(LeadType leadType, String currentUserEmail) {
        CompanyUser employee = companyUserRepository.findByEmail(currentUserEmail).orElse(null);
        if (employee == null) {
            return ApiResponseDto.builder().success(false).statusCode(403).message("Company user not found for this token").build();
        }

        List<Long> entityIds = assignmentRepository.findByLeadTypeAndAssignedTo_Id(leadType, employee.getId())
                .stream().map(LeadAssignment::getEntityId).toList();

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Assigned lead IDs fetched successfully")
                .data(entityIds)
                .build();
    }

    private LeadAssignmentResponse toAssignmentResponse(LeadAssignment a) {
        return LeadAssignmentResponse.builder()
                .entityId(a.getEntityId())
                .employeeId(a.getAssignedTo().getId())
                .employeeName(a.getAssignedTo().getName())
                .employeeEmail(a.getAssignedTo().getEmail())
                .assignedAt(a.getAssignedAt())
                .build();
    }

    private LeadRemarkResponse toRemarkResponse(LeadRemark r) {
        return LeadRemarkResponse.builder()
                .id(r.getId())
                .remark(r.getRemark())
                .employeeId(r.getAddedBy().getId())
                .employeeName(r.getAddedBy().getName())
                .createdAt(r.getCreatedAt())
                .build();
    }
}