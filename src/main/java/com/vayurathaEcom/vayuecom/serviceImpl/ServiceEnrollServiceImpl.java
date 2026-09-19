package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.ServiceEnrollmentRequestDto;
import com.vayurathaEcom.vayuecom.DTO.request.ServiceEnrollmentSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.request.UpdateServiceEnrollmentStatusRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.PageResponse;
import com.vayurathaEcom.vayuecom.DTO.response.ServiceEnrollmentResponse;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.mapper.ServiceEnrollmentMapper;
import com.vayurathaEcom.vayuecom.repository.ServiceEnrollmentRepository;
import com.vayurathaEcom.vayuecom.service.EmailService;
import com.vayurathaEcom.vayuecom.service.ServiceEnrollService;
import com.vayurathaEcom.vayuecom.specification.ServiceEnrollmentSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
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
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ServiceEnrollServiceImpl implements ServiceEnrollService {
    private final ServiceEnrollmentRepository repository;
    private final FileExportImportService fileService;
    private final EmailService emailService;
    private static final String COMPANY ="VAYURATHA PRIVATE LIMITED";
    private static final String REPORT ="Service Enrollment Report";

    private static final Set<String> ALLOWED_SORT =Set.of("createdAt", "updatedAt","fullName", "serviceName", "status");

    @Override
    public ApiResponseDto<?> enroll(ServiceEnrollmentRequestDto dto) {
        // Build entity
        ServiceEnrollment enrollment =
                ServiceEnrollment.builder()
                        .serviceEnrollmentId(generateServiceEnrollmentId())
                        .fullName(dto.getFullName())
                        .serviceName(dto.getServiceName())
                        .email(dto.getEmail())
                        .mobileNumber(dto.getMobileNumber())
                        .bookingDate(dto.getBookingDate())
                        .slotTime(dto.getSlotTime())
                        .address(dto.getAddress())
                        .additionalNotes(
                                dto.getAdditionalNotes())
                        .status(EnrollmentStatus.PENDING)
                        .build();

        ServiceEnrollment saved =repository.save(enrollment);

        try {
            emailService.sendEmail(
                    dto.getEmail(),
                    "Service Booking Confirmed — " + dto.getServiceName(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.serviceBooked(dto.getFullName(), dto.getServiceName(), dto.getBookingDate(), dto.getSlotTime())
            );
        } catch (Exception e) {
            log.error("Failed to send service-booked email: {}", e.getMessage());
        }

        log.info("Service enrollment created: {}",saved.getServiceEnrollmentId());

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("Enrolled successfully! " +
                        "Our team will contact you shortly")
                .data(ServiceEnrollmentMapper
                        .toResponse(saved))
                .build();
    }

    @Override
    public ApiResponseDto<?> getAll() {
        List<ServiceEnrollment> list = repository.findAll().stream()
                .sorted(java.util.Comparator.comparingLong(ServiceEnrollment::getId))
                .toList();

        if (list.isEmpty()) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("No enrollments found")
                    .build();
        }

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Fetched " + list.size() +
                        " enrollments")
                .data(list.stream()
                        .map(ServiceEnrollmentMapper
                                ::toResponse)
                        .toList())
                .build();
    }

    @Override
    public ApiResponseDto<?> getById(Long id) {
        return repository.findById(id)
                .<ApiResponseDto<?>>map(e -> ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message("Enrollment found")
                        .data(ServiceEnrollmentMapper
                                .toResponse(e))
                        .build())
                .orElseGet(() ->
                        ApiResponseDto.builder()
                                .success(false)
                                .statusCode(404)
                                .message("Enrollment not found " +
                                        "with ID: " + id)
                                .build());
    }

    @Override
    public ApiResponseDto<?> search(ServiceEnrollmentSearchRequest request) {
        Pageable pageable = buildPageable(request);

        Page<ServiceEnrollment> page =repository.findAll(ServiceEnrollmentSpecification.search(request),pageable);

        if (page.isEmpty()) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("No enrollments found " +
                            "for given filters")
                    .build();
        }

        PageResponse<ServiceEnrollmentResponse>
                response = PageResponse.<ServiceEnrollmentResponse>builder()
                .content(page.getContent().stream()
                        .map(ServiceEnrollmentMapper
                                ::toResponse)
                        .toList())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(
                        page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Found " +
                        page.getTotalElements() +
                        " enrollments")
                .data(response)
                .build();
    }

    @Override
    public ApiResponseDto<?> updateStatus(Long id, UpdateServiceEnrollmentStatusRequest request) {
        ServiceEnrollment enrollment =
                repository.findById(id).orElse(null);

        if (enrollment == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Enrollment not found " +
                            "with ID: " + id)
                    .build();
        }

        EnrollmentStatus oldStatus =enrollment.getStatus();
        enrollment.setStatus(request.getStatus());
        repository.save(enrollment);

        try {
            emailService.sendEmail(
                    enrollment.getEmail(),
                    "Booking Status Update — " + enrollment.getServiceName(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.statusUpdate(
                            enrollment.getFullName(),
                            enrollment.getServiceEnrollmentId(),
                            request.getStatus().name())
            );
        } catch (Exception e) {
            log.error("Failed to send service-status email: {}", e.getMessage());
        }

        log.info("Enrollment {} status: {} → {}",
                enrollment.getServiceEnrollmentId(),
                oldStatus, request.getStatus());

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Status updated from '" +
                        oldStatus + "' to '" +
                        request.getStatus() + "'")
                .data(ServiceEnrollmentMapper
                        .toResponse(enrollment))
                .build();
    }

    @Override
    public ByteArrayInputStream export(ServiceEnrollmentSearchRequest request) {
        if (request.getExportType() == null) {
            throw new RuntimeException(
                    "Export type required " +
                            "(EXCEL / PDF / CSV)");
        }

        List<ServiceEnrollment> data;

        if (request.getEnrollmentIds() != null &&
                !request.getEnrollmentIds().isEmpty()) {
            data = repository
                    .findByServiceEnrollmentIdIn(
                            request.getEnrollmentIds());
        } else {
            data = repository.findAll(
                    ServiceEnrollmentSpecification
                            .search(request));
        }

        if (data.isEmpty()) {
            throw new RuntimeException(
                    "No enrollments found to export");
        }

        log.info("Exporting {} enrollments as {}",
                data.size(), request.getExportType());

        return fileService.export(
                data,
                request.getExportType(),
                COMPANY,
                REPORT,
                ServiceEnrollment.class);
    }

    @Override
    public ImportResult<ServiceEnrollment> importFile(MultipartFile file) {
        GenericImporter.RowMapper<ServiceEnrollment>
                mapper = new GenericImporter.RowMapper<>() {

            @Override
            public ServiceEnrollment mapExcelRow(
                    Row row, int rowNum)
                    throws Exception {
                return parseRow(rowNum,
                        getCell(row, 0), // fullName
                        getCell(row, 1), // serviceName
                        getCell(row, 2), // email
                        getCell(row, 3), // mobile
                        getCell(row, 4), // bookingDate
                        getCell(row, 5), // slotTime
                        getCell(row, 6), // address
                        getCell(row, 7)  // notes
                );
            }

            @Override
            public ServiceEnrollment mapCsvRow(
                    String[] cols, int rowNum)
                    throws Exception {
                return parseRow(rowNum,
                        col(cols, 0),
                        col(cols, 1),
                        col(cols, 2),
                        col(cols, 3),
                        col(cols, 4),
                        col(cols, 5),
                        col(cols, 6),
                        col(cols, 7));
            }

            private String col(
                    String[] c, int i) {
                return i < c.length
                        ? c[i].trim() : "";
            }

            private String getCell(
                    Row row, int col) {
                Cell cell = row.getCell(col,
                        Row.MissingCellPolicy
                                .RETURN_BLANK_AS_NULL);
                if (cell == null) return "";
                return switch (cell.getCellType()) {
                    case STRING ->
                            cell.getStringCellValue()
                                    .trim();
                    case NUMERIC -> {
                        double v =
                                cell.getNumericCellValue();
                        yield v == Math.floor(v)
                                ? String.valueOf((long) v)
                                : String.valueOf(v);
                    }
                    default -> "";
                };
            }
        };
        GenericImporter.DuplicateChecker
                <ServiceEnrollment> checker =
                (item, existing) -> {

                    // DB check
                    if (repository.existsByEmailAndServiceName(
                            item.getEmail(),
                            item.getServiceName())) {
                        return "Email '" + item.getEmail() +
                                "' already enrolled for '" +
                                item.getServiceName() + "' in DB";
                    }
                    if (repository
                            .existsByMobileNumberAndServiceName(
                                    item.getMobileNumber(),
                                    item.getServiceName())) {
                        return "Mobile '" +
                                item.getMobileNumber() +
                                "' already enrolled for '" +
                                item.getServiceName() + "' in DB";
                    }

                    // Batch check
                    for (ServiceEnrollment e : existing) {
                        if (e.getEmail().equalsIgnoreCase(
                                item.getEmail()) &&
                                e.getServiceName()
                                        .equalsIgnoreCase(
                                                item.getServiceName())) {
                            return "Duplicate email + " +
                                    "service in file";
                        }
                    }
                    return null;
                };

        ImportResult<ServiceEnrollment> result =
                fileService.importFile(
                        file, mapper, checker);

        // Save + Generate IDs
        if (!result.getSuccessItems().isEmpty()) {
            saveWithId(result.getSuccessItems());
            log.info("Imported {} enrollments",
                    result.getSuccessCount());
        }
        return result;
    }

    private ServiceEnrollment parseRow(
            int rowNum,
            String fullName,
            String serviceName,
            String email,
            String mobile,
            String bookingDate,
            String slotTime,
            String address,
            String notes) {

        if (fullName.isBlank())
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Full name is required");

        if (serviceName.isBlank())
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Service name is required");

        if (email.isBlank() ||
                !email.matches(
                        "^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$"))
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Invalid email → " + email);

        if (mobile.isBlank() ||
                !mobile.matches("^[6-9]\\d{9}$"))
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Invalid mobile → " + mobile);

        if (bookingDate.isBlank())
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Booking date is required");

        if (slotTime.isBlank())
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Slot time is required");

        if (address.isBlank())
            throw new RuntimeException(
                    "Row " + rowNum +
                            ": Address is required");

        return ServiceEnrollment.builder()
                .serviceEnrollmentId(generateServiceEnrollmentId())
                .fullName(fullName.trim())
                .serviceName(serviceName.trim())
                .email(email.trim().toLowerCase())
                .mobileNumber(mobile.trim())
                .bookingDate(bookingDate.trim())
                .slotTime(slotTime.trim())
                .address(address.trim())
                .additionalNotes(notes)
                .status(EnrollmentStatus.PENDING)
                .build();
    }

    private void saveWithId(
            List<ServiceEnrollment> items) {
        for (ServiceEnrollment e : items) {
            if (e.getServiceEnrollmentId() == null ||
                    e.getServiceEnrollmentId().isBlank()) {
                e.setServiceEnrollmentId(
                        generateServiceEnrollmentId());
            }
            repository.save(e);
        }
    }

    private synchronized String generateServiceEnrollmentId() {
        int nextNumber = Optional
                .ofNullable(repository
                        .findMaxServiceEnrollmentNumber())
                .orElse(0) + 1;
        return String.format("SE%04d", nextNumber);
    }

    private Pageable buildPageable(
            ServiceEnrollmentSearchRequest request) {

        int page = Optional
                .ofNullable(request.getPage())
                .filter(p -> p >= 0).orElse(0);

        int size = Optional
                .ofNullable(request.getSize())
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
}
