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
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enitity.services.ServicePackage;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.mapper.ServiceEnrollmentMapper;
import com.vayurathaEcom.vayuecom.repository.ServiceEnrollmentRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.repository.services.ServicePackageRepository;
import com.vayurathaEcom.vayuecom.service.EmailService;
import com.vayurathaEcom.vayuecom.service.ServiceEnrollService;
import com.vayurathaEcom.vayuecom.service.pilot.PilotNotificationService;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Service
@Slf4j
@RequiredArgsConstructor
public class ServiceEnrollServiceImpl implements ServiceEnrollService {
    private final ServiceEnrollmentRepository repository;
    private final com.vayurathaEcom.vayuecom.repository.ArchivedRecordRepository archivedRecordRepository;
    private final FileExportImportService fileService;
    private final EmailService emailService;
    private static final String COMPANY = "VAYURATHA PRIVATE LIMITED";
    private static final String REPORT = "Service Enrollment Report";

    private final ServicePackageRepository packageRepository;
    private final UserRepository userRepository;
    private final PilotNotificationService pilotNotificationService;
    private final com.vayurathaEcom.vayuecom.service.PaymentProofService paymentProofService;
    private final com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService promoCoupons;

    private static final Set<String> ALLOWED_SORT = Set.of("createdAt", "updatedAt", "fullName", "serviceName", "status");

    @Override
    @Transactional
    public ApiResponseDto<?> enroll(ServiceEnrollmentRequestDto dto) {
        if (dto.getPackageId() == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Package selection is required")
                    .build();
        }

        ServicePackage selectedPackage = packageRepository.findById(dto.getPackageId()).orElse(null);
        if (selectedPackage == null || !Boolean.TRUE.equals(selectedPackage.getActive())) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Selected package is invalid or inactive")
                    .build();
        }

        ServiceEntity parentService = selectedPackage.getService();
        if (parentService == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Associated service not found for selected package")
                    .build();
        }

        if (dto.getServiceId() != null && !Long.valueOf(parentService.getId()).equals(dto.getServiceId())) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(400)
                    .message("Package does not belong to the selected service")
                    .build();
        }

        String resolvedServiceName = parentService.getServiceName() != null
                ? parentService.getServiceName()
                : (dto.getServiceName() != null ? dto.getServiceName().trim() : "");

        String normalizedEmail = dto.getEmail() != null ? dto.getEmail().trim().toLowerCase() : "";
        String normalizedMobile = dto.getMobileNumber() != null ? dto.getMobileNumber().trim() : "";

        // Resolve customer's fixed OTP (one fixed 4-digit OTP per User)
        User customer = userRepository.findByEmail(normalizedEmail)
                .orElseGet(() -> userRepository.findByMobile(normalizedMobile).orElse(null));

        String fixedCustomerOtp = (customer != null)
                ? getOrCreateFixedServiceOtp(customer)
                : generateFourDigitOtp();

        // Package Fare + 18% GST to match mobile checkout bill summary
        BigDecimal baseFare = selectedPackage.getPrice() != null
                ? selectedPackage.getPrice()
                : BigDecimal.ZERO;
        // Paid with a coupon: the fare is the lower one the payment was made for
        var coupon = dto.getPaymentReference() == null ? java.util.Optional.<com.vayurathaEcom.vayuecom.enitity.coupon.CouponRedemption>empty()
                : promoCoupons.usedForPayment(dto.getPaymentReference().trim())
                        .filter(r -> com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.SERVICE.equals(r.getTarget()));
        if (coupon.isPresent()) {
            baseFare = coupon.get().getFinalAmount();
        }
        BigDecimal gstAmount = baseFare
                .multiply(new BigDecimal("0.18"))
                .setScale(0, RoundingMode.HALF_UP);
        BigDecimal totalAmountWithGst = baseFare.add(gstAmount);

        boolean isPaid = dto.getPaymentReference() != null && !dto.getPaymentReference().isBlank();
        if (isPaid) {
            paymentProofService.requirePaid(dto.getPaymentReference(), totalAmountWithGst,
                    "srv_pkg_" + selectedPackage.getId() + "_");
        }

        ServiceEnrollment enrollment = ServiceEnrollment.builder()
                .serviceEnrollmentId(generateServiceEnrollmentId())
                .serviceId(parentService.getId())
                .serviceName(resolvedServiceName)
                .packageId(selectedPackage.getId())
                .packageName(selectedPackage.getName())
                .amount(totalAmountWithGst)
                .paymentStatus(isPaid ? "PAID" : "PENDING_PAYMENT")
                .paymentReference(isPaid ? dto.getPaymentReference().trim() : null)
                .startJobOtp(fixedCustomerOtp)
                .fullName(dto.getFullName() != null ? dto.getFullName().trim() : "")
                .email(normalizedEmail)
                .mobileNumber(normalizedMobile)
                .bookingDate(dto.getBookingDate() != null ? dto.getBookingDate().trim() : "")
                .slotTime(dto.getSlotTime() != null ? dto.getSlotTime().trim() : "")
                .address(dto.getAddress() != null ? dto.getAddress().trim() : "")
                .additionalNotes(dto.getAdditionalNotes() != null ? dto.getAdditionalNotes().trim() : "N/A")
                .siteLat(validLat(dto.getSiteLat(), dto.getSiteLng()) ? dto.getSiteLat() : null)
                .siteLng(validLat(dto.getSiteLat(), dto.getSiteLng()) ? dto.getSiteLng() : null)
                .status(EnrollmentStatus.PENDING)
                .build();

        ServiceEnrollment saved = repository.save(enrollment);
        coupon.ifPresent(r -> promoCoupons.attachReference(r.getId(), saved.getServiceEnrollmentId()));
        pilotNotificationService.pilotsNewJob(saved);

        try {
            emailService.sendEmail(
                    saved.getEmail(),
                    "Service Booking Confirmed — " + saved.getServiceName() + " (" + saved.getPackageName() + ")",
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.serviceBooked(
                            saved.getFullName(),
                            saved.getServiceName() + " - " + saved.getPackageName(),
                            saved.getBookingDate(),
                            saved.getSlotTime()
                    )
            );
        } catch (Exception e) {
            log.error("Failed to send service-booked email: {}", e.getMessage());
        }

        log.info("Service enrollment created: {} with package '{}' (Total ₹{} incl. GST)",
                saved.getServiceEnrollmentId(),
                saved.getPackageName(),
                saved.getAmount());

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("Enrolled successfully! Our team will contact you shortly")
                .data(ServiceEnrollmentMapper.toResponse(saved))
                .build();
    }

    private static boolean validLat(Double lat, Double lng) {
        return lat != null && lng != null && lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180 && !(lat == 0 && lng == 0);
    }

    private String getOrCreateFixedServiceOtp(User user) {
        if (user.getServiceOtp() == null || user.getServiceOtp().isBlank()) {
            user.setServiceOtp(generateFourDigitOtp());
            user = userRepository.save(user);
        }
        return user.getServiceOtp();
    }

    private String generateFourDigitOtp() {
        int code = ThreadLocalRandom.current().nextInt(0, 10000);
        return String.format("%04d", code);
    }

    @Override
    public ApiResponseDto<?> getAll() {
        List<ServiceEnrollment> list = repository.findAll().stream()
                .sorted(Comparator.comparingLong(ServiceEnrollment::getId))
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
                .message("Fetched " + list.size() + " enrollments")
                .data(list.stream().map(ServiceEnrollmentMapper::toResponse).toList())
                .build();
    }

    @Override
    public ApiResponseDto<?> getById(Long id) {
        return repository.findById(id)
                .<ApiResponseDto<?>>map(e -> ApiResponseDto.builder()
                        .success(true)
                        .statusCode(200)
                        .message("Enrollment found")
                        .data(ServiceEnrollmentMapper.toResponse(e))
                        .build())
                .orElseGet(() -> ApiResponseDto.builder()
                        .success(false)
                        .statusCode(404)
                        .message("Enrollment not found with ID: " + id)
                        .build());
    }

    @Override
    public ApiResponseDto<?> search(ServiceEnrollmentSearchRequest request) {
        Pageable pageable = buildPageable(request);

        Page<ServiceEnrollment> page = repository.findAll(ServiceEnrollmentSpecification.search(request), pageable);

        if (page.isEmpty()) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("No enrollments found for given filters")
                    .build();
        }

        PageResponse<ServiceEnrollmentResponse> response = PageResponse.<ServiceEnrollmentResponse>builder()
                .content(page.getContent().stream().map(ServiceEnrollmentMapper::toResponse).toList())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Found " + page.getTotalElements() + " enrollments")
                .data(response)
                .build();
    }

    @Override
    public ApiResponseDto<?> updateStatus(Long id, UpdateServiceEnrollmentStatusRequest request) {
        ServiceEnrollment enrollment = repository.findById(id).orElse(null);

        if (enrollment == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Enrollment not found with ID: " + id)
                    .build();
        }

        EnrollmentStatus oldStatus = enrollment.getStatus();
        com.vayurathaEcom.vayuecom.util.StatusRules.check(com.vayurathaEcom.vayuecom.util.StatusRules.ENROLLMENT, oldStatus, request.getStatus());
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
                .message("Status updated from '" + oldStatus + "' to '" + request.getStatus() + "'")
                .data(ServiceEnrollmentMapper.toResponse(enrollment))
                .build();
    }

    @Override
    public ByteArrayInputStream export(ServiceEnrollmentSearchRequest request) {
        if (request.getExportType() == null) {
            throw new RuntimeException("Export type required (EXCEL / PDF / CSV)");
        }

        List<ServiceEnrollment> data;

        if (request.getEnrollmentIds() != null && !request.getEnrollmentIds().isEmpty()) {
            data = repository.findByServiceEnrollmentIdIn(request.getEnrollmentIds());
        } else {
            // filter-based export leaves out enrollments archived from Bookings (lead type SERVICE)
            java.util.Set<Long> archivedIds = archivedRecordRepository
                    .findByLeadType(com.vayurathaEcom.vayuecom.enums.LeadType.SERVICE)
                    .stream()
                    .map(com.vayurathaEcom.vayuecom.enitity.ArchivedRecord::getEntityId)
                    .collect(java.util.stream.Collectors.toSet());
            data = repository.findAll(ServiceEnrollmentSpecification.search(request)).stream()
                    .filter(e -> !archivedIds.contains(e.getId()))
                    .toList();
        }

        if (data.isEmpty()) {
            throw new RuntimeException("No enrollments found to export");
        }

        log.info("Exporting {} enrollments as {}", data.size(), request.getExportType());

        return fileService.export(
                data,
                request.getExportType(),
                COMPANY,
                REPORT,
                ServiceEnrollment.class);
    }

    @Override
    public ImportResult<ServiceEnrollment> importFile(MultipartFile file) {
        GenericImporter.RowMapper<ServiceEnrollment> mapper = new GenericImporter.RowMapper<>() {

            @Override
            public ServiceEnrollment mapExcelRow(Row row, int rowNum) throws Exception {
                return parseRow(rowNum,
                        getCell(row, 0),
                        getCell(row, 1),
                        getCell(row, 2),
                        getCell(row, 3),
                        getCell(row, 4),
                        getCell(row, 5),
                        getCell(row, 6),
                        getCell(row, 7)
                );
            }

            @Override
            public ServiceEnrollment mapCsvRow(String[] cols, int rowNum) throws Exception {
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

            private String col(String[] c, int i) {
                return i < c.length ? c[i].trim() : "";
            }

            private String getCell(Row row, int col) {
                Cell cell = row.getCell(col, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                if (cell == null) return "";
                return GenericImporter.cellToString(cell);
            }
        };

        GenericImporter.DuplicateChecker<ServiceEnrollment> checker = (item, existing) -> {
            if (repository.existsByEmailAndServiceName(item.getEmail(), item.getServiceName())) {
                return "Email '" + item.getEmail() + "' already enrolled for '" + item.getServiceName() + "' in DB";
            }
            if (repository.existsByMobileNumberAndServiceName(item.getMobileNumber(), item.getServiceName())) {
                return "Mobile '" + item.getMobileNumber() + "' already enrolled for '" + item.getServiceName() + "' in DB";
            }
            for (ServiceEnrollment e : existing) {
                if (e.getEmail().equalsIgnoreCase(item.getEmail())
                        && e.getServiceName().equalsIgnoreCase(item.getServiceName())) {
                    return "Duplicate email + service in file";
                }
            }
            return null;
        };

        ImportResult<ServiceEnrollment> result = fileService.importFile(file, mapper, checker);

        if (!result.getSuccessItems().isEmpty()) {
            saveWithId(result.getSuccessItems());
            log.info("Imported {} enrollments", result.getSuccessCount());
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
            throw new RuntimeException("Row " + rowNum + ": Full name is required");

        if (serviceName.isBlank())
            throw new RuntimeException("Row " + rowNum + ": Service name is required");

        if (email.isBlank() || !email.matches("^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$"))
            throw new RuntimeException("Row " + rowNum + ": Invalid email → " + email);

        if (mobile.isBlank() || !mobile.matches("^[6-9]\\d{9}$"))
            throw new RuntimeException("Row " + rowNum + ": Invalid mobile → " + mobile);

        if (bookingDate.isBlank())
            throw new RuntimeException("Row " + rowNum + ": Booking date is required");

        if (slotTime.isBlank())
            throw new RuntimeException("Row " + rowNum + ": Slot time is required");

        if (address.isBlank())
            throw new RuntimeException("Row " + rowNum + ": Address is required");

        return ServiceEnrollment.builder()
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

    private void saveWithId(List<ServiceEnrollment> items) {
        for (ServiceEnrollment e : items) {
            if (e.getServiceEnrollmentId() == null || e.getServiceEnrollmentId().isBlank()) {
                e.setServiceEnrollmentId(generateServiceEnrollmentId());
            }
            repository.save(e);
        }
    }

    private synchronized String generateServiceEnrollmentId() {
        int nextNumber = Optional.ofNullable(repository.findMaxServiceEnrollmentNumber()).orElse(0) + 1;
        return String.format("SE%04d", nextNumber);
    }

    private Pageable buildPageable(ServiceEnrollmentSearchRequest request) {
        int page = Optional.ofNullable(request.getPage()).filter(p -> p >= 0).orElse(0);
        int size = Optional.ofNullable(request.getSize()).filter(s -> s > 0 && s <= 100).orElse(10);
        String sortBy = Optional.ofNullable(request.getSortBy()).filter(ALLOWED_SORT::contains).orElse("createdAt");

        Sort.Direction direction;
        try {
            direction = Sort.Direction.fromString(Optional.ofNullable(request.getSortDirection()).orElse("DESC"));
        } catch (Exception e) {
            direction = Sort.Direction.DESC;
        }

        return PageRequest.of(page, size, Sort.by(direction, sortBy));
    }
}