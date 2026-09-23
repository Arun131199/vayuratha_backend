package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.EnrollmentSearchRequest;

import com.vayurathaEcom.vayuecom.DTO.request.RpcRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.UpdateEnrollmentStatusRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.EnrollmentResponse;
import com.vayurathaEcom.vayuecom.DTO.response.PageResponse;
import com.vayurathaEcom.vayuecom.specification.RpcSpecification;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.mapper.EnrollmentMapper;
import com.vayurathaEcom.vayuecom.repository.RpcRepository;

import com.vayurathaEcom.vayuecom.service.RpcService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class RpcServiceImpl implements RpcService {
    @Autowired
    private final RpcRepository repository;
    private final FileExportImportService fileService;
    private final com.vayurathaEcom.vayuecom.repository.StudentRepository studentRepository;

    private final com.vayurathaEcom.vayuecom.repository.CompanyUserRepository companyUserRepository;
    private final com.vayurathaEcom.vayuecom.repository.RpcRemarkRepository rpcRemarkRepository;

    private static final String COMPANY =
            "VAYURATHA PRIVATE LIMITED";
    private static final String REPORT_TITLE =
            "RPC Enrollment Report";

    private static final Set<String> ALLOWED_SORT = Set.of(
            "createdAt", "updatedAt", "username",
            "age", "status", "city", "country");

    @Override
    public ApiResponseDto<?> enroll(RpcRequestDTO requestDTO) {
        RpcEnroll enroll= RpcEnroll.builder().
                username(requestDTO.getUsername())
                .email(requestDTO.getEmail())
                .mobile(requestDTO.getMobile())
                .age(requestDTO.getAge())
                .gender(requestDTO.getGender())
                .address(requestDTO.getAddress())
                .city(requestDTO.getCity())
                .state(requestDTO.getState())
                .postalCode(requestDTO.getPostalCode())
                .status(EnrollmentStatus.PENDING)
                .country(requestDTO.getCountry())
                .build();

        enroll = repository.save(enroll);
        String enrollmentId = String.format("RPC%03d", enroll.getId());
        enroll.setEnrollmentId(enrollmentId);
        repository.save(enroll);

        return ApiResponseDto.builder()
                .success(true)
                .message("RPC Enrolled successfully.Our team contact shortly")
                .statusCode(201).
                data(enroll)
                .build();
    }

    @Override
    public ApiResponseDto<?> getAllEnrollments() {
        List<RpcEnroll> rpcEnrolls=repository.findAll().stream()
                .sorted(java.util.Comparator.comparing(RpcEnroll::getId))
                .toList();

        if(rpcEnrolls.isEmpty()){
            return ApiResponseDto.builder()
                    .success(false)
                    .message("No enrollment found")
                    .statusCode(404)
                    .data(null)
                    .build();
        }

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Enrollment fetched successfully")
                .data(rpcEnrolls)
                .build();
    }

    @Override
    public ApiResponseDto<?> getEnrollmentById(Long id) {
        RpcEnroll enroll = repository.findById(id).orElse(null);
        if (enroll == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Enrollment not found")
                    .build();
        }
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Enrollment found")
                .data(enroll)
                .build();
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ApiResponseDto<?> updateEnrollmentStatus(Long id, UpdateEnrollmentStatusRequest request) {
        RpcEnroll enroll=repository.findById(id).orElse(null);
        if(enroll==null){
            return ApiResponseDto.builder()
                    .message("Enrollment not found")
                    .success(false)
                    .statusCode(404)
                    .data(null)
                    .build();
        }

        com.vayurathaEcom.vayuecom.enums.EnrollmentStatus oldStatus = enroll.getStatus();
        enroll.setStatus(request.getStatus());
        if (request.getRemarks() != null && !request.getRemarks().isBlank()) {
            enroll.setAdminNotes(request.getRemarks());
        }
        repository.save(enroll);

        // Auto-create Student record when RPC enrollment moves to ENROLLED
        if (request.getStatus() == com.vayurathaEcom.vayuecom.enums.EnrollmentStatus.ENROLLED
                && oldStatus != com.vayurathaEcom.vayuecom.enums.EnrollmentStatus.ENROLLED) {
            createStudentFromRpcEnrollment(enroll);
        }

        return ApiResponseDto.builder()
                .success(true)
                .message("Enrollment Status of the "+ id +" id updated successfully")
                .statusCode(200)
                .data(enroll)
                .build();

    }

    private void createStudentFromRpcEnrollment(RpcEnroll enroll) {
        if (studentRepository.existsByEmail(enroll.getEmail())) {
            log.info("Student already exists for email {}, skipping auto-create", enroll.getEmail());
            return;
        }

        long count = studentRepository.count() + 1;
        String studentId;
        do {
            studentId = String.format("STU%03d", count);
            count++;
        } while (studentRepository.existsByStudentId(studentId));

        com.vayurathaEcom.vayuecom.enitity.Student student =
                com.vayurathaEcom.vayuecom.enitity.Student.builder()
                        .studentId(studentId)
                        .fullName(enroll.getUsername())
                        .email(enroll.getEmail())
                        .mobile(enroll.getMobile())
                        .emergencyContact(enroll.getMobile())
                        .address(enroll.getAddress() + ", " + enroll.getCity() + ", " + enroll.getState())
                        .notes("Auto-created from RPC enrollment #" + enroll.getEnrollmentId())
                        .progressPercent(0)
                        .archived(false)
                        .build();

        studentRepository.save(student);
        log.info("Student auto-created from RPC enrollment: {} -> {}", enroll.getEnrollmentId(), studentId);
    }

    @Override
    public ApiResponseDto<?> searchEnrollments(EnrollmentSearchRequest request) {
        Pageable pageable=buildPageable(request);
        Page<RpcEnroll> page=repository.findAll(
                RpcSpecification.search(request),
                pageable
        );
        return buildSuccessResponse(page);
    }

    @Override
    public ByteArrayInputStream exportEnrollments(EnrollmentSearchRequest request) {
        if(request.getExportType()==null){
            throw new RuntimeException("ExportType is required"+"(EXCEL,CSV,PDF)");
        }

        List<RpcEnroll>data=getFilteredData(request);
        log.info("Exporting {} enrollments as {}",
                data.size(), request.getExportType());

        return fileService.export(
                data,
                request.getExportType(),
                COMPANY,
                REPORT_TITLE,
                RpcEnroll.class);
    }

    @Override
    public ImportResult<RpcEnroll> importEnrollments(MultipartFile file) {

        GenericImporter.RowMapper<RpcEnroll> mapper =
                new GenericImporter.RowMapper<>() {
                    @Override
                    public RpcEnroll mapExcelRow(
                            Row row, int rowNum)
                            throws Exception {
                        return parseRow(rowNum,
                                getCellStr(row, 0), // username
                                getCellStr(row, 1), // email
                                getCellStr(row, 2), // mobile
                                getCellStr(row, 3), // age
                                getCellStr(row, 4), // gender
                                getCellStr(row, 5), // address
                                getCellStr(row, 6), // city
                                getCellStr(row, 7), // state
                                getCellStr(row, 8), // postalCode
                                getCellStr(row, 9)  // country
                        );
                    }

                    @Override
                    public RpcEnroll mapCsvRow(
                            String[] cols, int rowNum)
                            throws Exception {
                        return parseRow(rowNum,
                                getCol(cols, 0),
                                getCol(cols, 1),
                                getCol(cols, 2),
                                getCol(cols, 3),
                                getCol(cols, 4),
                                getCol(cols, 5),
                                getCol(cols, 6),
                                getCol(cols, 7),
                                getCol(cols, 8),
                                getCol(cols, 9));
                    }

                    private String getCol(
                            String[] cols, int i) {
                        return i < cols.length
                                ? cols[i].trim() : "";
                    }
                };

        GenericImporter.DuplicateChecker<RpcEnroll>
                checker = (item, existing) -> {
            if (repository.existsByEmail(
                    item.getEmail())) {
                return "Email already exists in DB: "
                        + item.getEmail();
            }
            if (repository.existsByMobile(
                    item.getMobile())) {
                return "Mobile already exists in DB: "
                        + item.getMobile();
            }

            for (RpcEnroll e : existing) {
                if (e.getEmail().equalsIgnoreCase(
                        item.getEmail())) {
                    return "Duplicate email in file: "
                            + item.getEmail();
                }
                if (e.getMobile().equals(
                        item.getMobile())) {
                    return "Duplicate mobile in file: "
                            + item.getMobile();
                }
            }
            return  null;
        };

        ImportResult<RpcEnroll> result=fileService.importFile(
                file,mapper,checker
        );

        if (!result.getSuccessItems().isEmpty()) {
            saveWithEnrollmentId(
                    result.getSuccessItems());
            log.info("Imported {} enrollments",
                    result.getSuccessCount());
        }

        return result;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ApiResponseDto<?> assignLead(Long id, com.vayurathaEcom.vayuecom.DTO.request.AssignLeadRequest request) {
        RpcEnroll enroll = repository.findById(id).orElse(null);
        if (enroll == null) {
            return ApiResponseDto.builder()
                    .success(false).statusCode(404).message("Enrollment not found").build();
        }

        com.vayurathaEcom.vayuecom.enitity.CompanyUser employee =
                companyUserRepository.findById(request.getEmployeeId()).orElse(null);
        if (employee == null) {
            return ApiResponseDto.builder()
                    .success(false).statusCode(404).message("Employee not found").build();
        }

        enroll.setAssignedTo(employee);
        enroll.setAssignedAt(java.time.LocalDateTime.now());
        repository.save(enroll);

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Lead assigned to " + employee.getName() + " successfully")
                .data(enroll)
                .build();
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ApiResponseDto<?> addRemark(Long id, com.vayurathaEcom.vayuecom.DTO.request.AddRemarkRequest request, String currentUserEmail) {
        RpcEnroll enroll = repository.findById(id).orElse(null);
        if (enroll == null) {
            return ApiResponseDto.builder()
                    .success(false).statusCode(404).message("Enrollment not found").build();
        }

        com.vayurathaEcom.vayuecom.enitity.CompanyUser employee =
                companyUserRepository.findByEmail(currentUserEmail).orElse(null);
        if (employee == null) {
            return ApiResponseDto.builder()
                    .success(false).statusCode(403).message("Company user not found for this token").build();
        }

        com.vayurathaEcom.vayuecom.enitity.RpcRemark remark =
                com.vayurathaEcom.vayuecom.enitity.RpcRemark.builder()
                        .rpcEnroll(enroll)
                        .addedBy(employee)
                        .remark(request.getRemark())
                        .build();

        rpcRemarkRepository.save(remark);

        return ApiResponseDto.builder()
                .success(true).statusCode(201)
                .message("Remark added successfully")
                .data(remark)
                .build();
    }

    @Override
    public ApiResponseDto<?> getRemarks(Long id) {
        if (!repository.existsById(id)) {
            return ApiResponseDto.builder()
                    .success(false).statusCode(404).message("Enrollment not found").build();
        }

        java.util.List<com.vayurathaEcom.vayuecom.DTO.response.RemarkResponse> remarks =
                rpcRemarkRepository.findByRpcEnroll_IdOrderByCreatedAtDesc(id).stream()
                        .map(r -> com.vayurathaEcom.vayuecom.DTO.response.RemarkResponse.builder()
                                .id(r.getId())
                                .remark(r.getRemark())
                                .employeeId(r.getAddedBy().getId())
                                .employeeName(r.getAddedBy().getName())
                                .createdAt(r.getCreatedAt())
                                .build())
                        .toList();

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Remarks fetched successfully")
                .data(remarks)
                .build();
    }

    @Override
    public ApiResponseDto<?> getMyAssignedLeads(String currentUserEmail) {
        com.vayurathaEcom.vayuecom.enitity.CompanyUser employee =
                companyUserRepository.findByEmail(currentUserEmail).orElse(null);
        if (employee == null) {
            return ApiResponseDto.builder()
                    .success(false).statusCode(403).message("Company user not found for this token").build();
        }

        java.util.List<RpcEnroll> myLeads = repository.findAll().stream()
                .filter(e -> e.getAssignedTo() != null && e.getAssignedTo().getId().equals(employee.getId()))
                .sorted(java.util.Comparator.comparing(RpcEnroll::getId).reversed())
                .toList();

        return ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Assigned leads fetched successfully")
                .data(myLeads)
                .build();
    }

    private RpcEnroll parseRow(
            int rowNum,
            String username, String email,
            String mobile,  String ageStr,
            String gender,  String address,
            String city,    String state,
            String postal,  String country) {

        // Validations
        if (username == null || username.isBlank()) {
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Username is required");
        }
        if (email == null || email.isBlank()) {
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Email is required");
        }
        if (!email.matches(
                "^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$")) {
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Invalid email format → " + email);
        }
        if (mobile == null || mobile.isBlank()) {
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Mobile is required");
        }
        if (!mobile.matches("^[6-9]\\d{9}$")) {
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Invalid mobile → " + mobile);
        }

        // Age parse
        Integer age = null;
        if (ageStr != null && !ageStr.isBlank()) {
            try {
                age = Integer.parseInt(
                        ageStr.trim());
                if (age < 1 || age > 120) {
                    throw new RuntimeException(
                            "Row " + rowNum +
                                    ": Age must be 1–120");
                }
            } catch (NumberFormatException e) {
                throw new RuntimeException(
                        "Row " + rowNum +
                                ": Invalid age → " + ageStr);
            }
        }

        return RpcEnroll.builder()
                .username(username.trim())
                .email(email.trim().toLowerCase())
                .mobile(mobile.trim())
                .age(ageStr)
                .gender(gender)
                .address(address)
                .city(city)
                .state(state)
                .postalCode(postal)
                .country(country)
                .status(EnrollmentStatus.PENDING)
                .build();
    }

    private void saveWithEnrollmentId(List<RpcEnroll> items) {
        for (RpcEnroll e : items) {
            RpcEnroll saved = repository.save(e);
            saved.setEnrollmentId(
                    String.format("RPC%03d",
                            saved.getId()));
            repository.save(saved);
        }
    }

    private List<RpcEnroll> getFilteredData(EnrollmentSearchRequest request) {
        if (request.getEnrollmentId() != null &&
                !request.getEnrollmentId().isEmpty()) {
            return repository.findByEnrollmentIdIn(
                    request.getEnrollmentId());
        }

        // Filter-based export
        return repository.findAll(
                RpcSpecification.search(request));
    }

    private String getCellStr(Row row, int col) {
        Cell cell = row.getCell(col,
                Row.MissingCellPolicy
                        .RETURN_BLANK_AS_NULL);
        if (cell == null) return "";

        return switch (cell.getCellType()) {
            case STRING ->
                    cell.getStringCellValue().trim();
            case NUMERIC -> {
                double v = cell.getNumericCellValue();
                yield v == Math.floor(v)
                        ? String.valueOf((long) v)
                        : String.valueOf(v);
            }
            case BOOLEAN ->
                    String.valueOf(
                            cell.getBooleanCellValue());
            default -> "";
        };
    }


    private Pageable buildPageable(EnrollmentSearchRequest request) {

        int page = Optional.ofNullable(request.getPage())
                .filter(p -> p >= 0).orElse(0);
        int size = Optional.ofNullable(request.getSize())
                .filter(s -> s > 0 && s <= 100)
                .orElse(10);
        String sortBy = Optional
                .ofNullable(request.getSortBy())
                .filter(ALLOWED_SORT::contains)
                .orElse("createdAt");

        Sort.Direction direction;
        try {
            direction = Sort.Direction.fromString(
                    Optional.ofNullable(
                                    request.getSortDirection())
                            .orElse("DESC"));
        } catch (Exception e) {
            direction = Sort.Direction.DESC;
        }

        return PageRequest.of(page, size,
                Sort.by(direction, sortBy));
    }

    private List<EnrollmentResponse> mapToResponse(
            List<RpcEnroll> enrollments) {
        return enrollments.stream()
                .map(EnrollmentMapper::toResponse)
                .toList();
    }

    private PageResponse<EnrollmentResponse>
    buildPageResponse(Page<RpcEnroll> page) {
        return PageResponse
                .<EnrollmentResponse>builder()
                .content(mapToResponse(
                        page.getContent()))
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    private ApiResponseDto<?> buildSuccessResponse(
            Page<RpcEnroll> page) {
        return ApiResponseDto
                .<PageResponse<EnrollmentResponse>>builder()
                .success(true)
                .statusCode(200)
                .message("Enrollments fetched successfully")
                .data(buildPageResponse(page))
                .build();
    }

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt",
            "updatedAt",
            "username",
            "age",
            "status",
            "city",
            "country"
    );
}