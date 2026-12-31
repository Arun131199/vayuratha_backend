package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.EnrollmentSearchRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.request.RpcPaymentVerifyRequest;
import com.vayurathaEcom.vayuecom.DTO.request.RpcSlotSelectionRequest;
import com.vayurathaEcom.vayuecom.DTO.request.UpdateEnrollmentStatusRequest;
import com.vayurathaEcom.vayuecom.DTO.response.*;
import com.vayurathaEcom.vayuecom.enitity.RpcBatchSlot;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import com.vayurathaEcom.vayuecom.repository.RpcBatchSlotRepository;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.specification.RpcSpecification;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import com.vayurathaEcom.vayuecom.enitity.RpcPayment;
import com.vayurathaEcom.vayuecom.enitity.Rpto;
import java.math.BigDecimal;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import com.vayurathaEcom.vayuecom.mapper.EnrollmentMapper;
import com.vayurathaEcom.vayuecom.repository.RpcRepository;
import com.vayurathaEcom.vayuecom.service.RpcBatchService;
import com.vayurathaEcom.vayuecom.service.RpcService;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.vayurathaEcom.vayuecom.service.RpcBatchNamer;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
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
    private final CloudinaryService cloudinaryService;
    private final com.vayurathaEcom.vayuecom.repository.CompanyUserRepository companyUserRepository;
    private final com.vayurathaEcom.vayuecom.repository.RpcRemarkRepository rpcRemarkRepository;
    private final RpcRepository rpcRepository;
    private final RpcBatchSlotRepository slotRepository;
    private final RazorpayClient razorpayClient;
    private final RpcBatchService rpcBatchService;
    private final RpcBatchNamer rpcBatchNamer;
    private final com.vayurathaEcom.vayuecom.service.rpto.RptoService rptoService;
    private final com.vayurathaEcom.vayuecom.repository.RpcPaymentRepository paymentRepository;
    private final com.vayurathaEcom.vayuecom.security.AccessGuard accessGuard;
    private final com.vayurathaEcom.vayuecom.service.course.CourseBatchService courseBatches;
    private final com.vayurathaEcom.vayuecom.service.RpcFileService files;
    private final com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService promoCoupons;
    private final com.vayurathaEcom.vayuecom.repository.ArchivedRecordRepository archivedRecordRepository;

    @Value("${razorpay.key-secret:${RAZORPAY_KEY_SECRET:}}")
    private String razorpayKeySecret;

    @Value("${razorpay.key-id:${RAZORPAY_KEY_ID:}}")
    private String razorpayKeyId;

    private static final String COMPANY = "VAYURATHA PRIVATE LIMITED";
    private static final String REPORT_TITLE = "RPC Enrollment Report";

    private static final Set<String> ALLOWED_SORT = Set.of(
            "createdAt", "updatedAt", "username",
            "age", "status", "city", "country"
    );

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
        // newest first, like the dashboard notifications, so a new enquiry is on the first page
        List<RpcEnroll> rpcEnrolls=repository.findAll().stream()
                .sorted(java.util.Comparator.comparing(RpcEnroll::getId).reversed())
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
    public byte[] getDocument(Long id, String type) {
        RpcEnroll enroll = repository.findById(id).orElse(null);
        return enroll == null ? null : files.read(enroll, type);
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
        com.vayurathaEcom.vayuecom.util.StatusRules.check(com.vayurathaEcom.vayuecom.util.StatusRules.ENROLLMENT, oldStatus, request.getStatus());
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

    @Override
    @Transactional
    public ApiResponseDto<?> enrollWithDocuments(RpcRequestDTO request,MultipartFile tenthMarksheet,MultipartFile aadhaarCard,MultipartFile passport, String savedFrom) {

        boolean saved = savedFrom != null && !savedFrom.isBlank();
        String tenthUrl = saved && blank(tenthMarksheet) ? files.savedFile(savedFrom, com.vayurathaEcom.vayuecom.service.RpcFileService.TENTH) : null;
        String aadhaarUrl = saved && blank(aadhaarCard) ? files.savedFile(savedFrom, com.vayurathaEcom.vayuecom.service.RpcFileService.AADHAAR) : null;
        String passportUrl = saved && blank(passport) ? files.savedFile(savedFrom, com.vayurathaEcom.vayuecom.service.RpcFileService.PASSPORT) : null;
        if (tenthUrl == null && blank(tenthMarksheet)) {
            return error(400, "10th marksheet is required");
        }
        if (aadhaarUrl == null && blank(aadhaarCard)) {
            return error(400, "Aadhaar card is required");
        }
        if (passportUrl == null && blank(passport)) {
            return error(400, "Passport is required");
        }

        long count = rpcRepository.count() + 1;
        String enrollmentId = String.format("RPC%03d", count);
        String folder = "rpc-documents/" + enrollmentId;
        if (tenthUrl == null) tenthUrl = cloudinaryService.uploadDocument(tenthMarksheet, folder);
        if (aadhaarUrl == null) aadhaarUrl = cloudinaryService.uploadDocument(aadhaarCard, folder);
        if (passportUrl == null) passportUrl = cloudinaryService.uploadDocument(passport, folder);
        RpcEnroll enrollment = RpcEnroll.builder()
                        .enrollmentId(enrollmentId)
                        .userId(accessGuard.mobileUserId())
                        .username(request.getUsername())
                        .email(request.getEmail())
                        .mobile(request.getMobile())
                        .age(request.getAge())
                        .gender(request.getGender())
                        .address(request.getAddress())
                        .city(request.getCity())
                        .state(request.getState())
                        .postalCode(request.getPostalCode())
                        .country(request.getCountry())
                        .tenthMarksheetUrl(tenthUrl)
                        .aadhaarCardUrl(aadhaarUrl)
                        .passportUrl(passportUrl)
                        .paymentStatus(PaymentStatus.PENDING)
                        .status(EnrollmentStatus.PAYMENT_PENDING)
                        .build();


        return success(201, "RPC enrollment created. Proceed to payment.", rpcRepository.save(enrollment).getEnrollmentId());
    }

    private static boolean blank(MultipartFile file) {
        return file == null || file.isEmpty();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> createPaymentOrder(String enrollmentId, String option, String couponCode, Long addOnSlotId, Long comboId, Long courseId) {
        RpcEnroll enrollment = rpcRepository.findByEnrollmentIdForUpdate(enrollmentId).orElse(null);
        if (enrollment == null) {
            return error(404, "RPC enrollment not found");
        }

        if (someoneElses(enrollment)) {
            return error(404, "RPC enrollment not found");
        }

        String type = option == null ? "FULL" : option.trim().toUpperCase(java.util.Locale.ROOT);
        boolean paid = enrollment.getPaymentStatus() == PaymentStatus.SUCCESS;
        BigDecimal amount;
        com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.Quote promo = null;
        com.vayurathaEcom.vayuecom.service.course.CourseAddOn addOn = null;
        BigDecimal addOnAmount = BigDecimal.ZERO, addOnNow = BigDecimal.ZERO;

        if ("BALANCE".equals(type)) {
            if (!isMine(enrollment)) {
                return error(404, "RPC enrollment not found");
            }
            amount = enrollment.getBalance();
            if (amount.signum() <= 0) {
                return error(400, "There is no balance to pay");
            }
        } else {
            if (paid) {
                return error(400, "Payment is already completed");
            }
            // The amount always comes from the RPTO, never from the app
            Rpto rpto = enrollment.getRpto() != null ? enrollment.getRpto() : rptoService.resolve(null);
            enrollment.setRpto(rpto);
            BigDecimal fee = rpto.getFee();
            if (addOnSlotId != null && (enrollment.getUserId() == null || !enrollment.getUserId().equals(accessGuard.mobileUserId()))) {
                return error(404, "RPC enrollment not found");
            }
            addOn = courseBatches.holdAddOn(enrollmentId, null, fee, addOnSlotId, comboId, enrollment.getUsername(), enrollment.getEmail(), enrollment.getMobile());
            if (addOn != null) {
                addOnAmount = addOn.price();
                fee = addOn.basePrice();
            }
            if (couponCode != null && !couponCode.isBlank()) {
                // The coupon cuts the whole fee; part payment then pays the first part of the lower fee
                try {
                    promo = promoCoupons.quote(enrollment.getUserId() != null ? enrollment.getUserId() : accessGuard.mobileUserId(),
                            couponCode, promoCoupons.targetFor(couponCode, addOn != null), fee.add(addOnAmount));
                } catch (org.springframework.web.server.ResponseStatusException ex) {
                    return error(ex.getStatusCode().value(), ex.getReason() != null ? ex.getReason() : "Invalid coupon");
                }
                // The coupon is for the whole booking; each course carries its share of it
                if (addOn != null) addOnAmount = addOn.afterDiscount(promo.discount(), promo.original());
                fee = promo.finalAmount().subtract(addOnAmount);
            }
            enrollment.setTotalFee(fee);
            BigDecimal courseInitial = courseBatches.rpcInitialAmount(courseId);
            var now = com.vayurathaEcom.vayuecom.service.course.CourseAddOn.payNow(type, fee,
                    courseInitial != null ? courseInitial : rpto.getInitialAmount(), addOn, addOnAmount);
            amount = now.base();
            addOnNow = now.addOn();
        }

        BigDecimal payNow = amount.add(addOnNow);
        if (payNow.signum() <= 0) {
            return error(400, "There is nothing to pay");
        }
        try {
            long paise = payNow.setScale(2, java.math.RoundingMode.HALF_UP).movePointRight(2).longValueExact();
            JSONObject options = new JSONObject();
            options.put("amount", paise);
            options.put("currency", "INR");
            options.put("receipt", enrollmentId);
            Order order = razorpayClient.orders.create(options);
            String orderId = order.get("id");
            paymentRepository.save(RpcPayment.builder()
                    .enrollmentId(enrollmentId).type(type).amount(amount)
                    .addOnEnrollmentId(addOn == null ? null : addOn.enrollmentId()).addOnAmount(addOn == null ? null : addOnNow).addOnFee(addOn == null ? null : addOnAmount)
                    .fee(paid ? null : enrollment.getTotalFee())
                    .status(RpcPayment.CREATED).razorpayOrderId(orderId).build());
            if (promo != null) {
                promoCoupons.reserve(promo, enrollment.getUserId() != null ? enrollment.getUserId() : accessGuard.mobileUserId(),
                        enrollmentId, orderId);
            }

            if (!paid) {
                enrollment.setRazorpayOrderId(orderId);
                enrollment.setPaymentStatus(PaymentStatus.PENDING);
                enrollment.setStatus(EnrollmentStatus.PAYMENT_PENDING);

                // Student is about to pay: give the held seat a fresh time window
                if (enrollment.getBatchSlot() != null && enrollment.getSlotReservedAt() != null) {
                    enrollment.setSlotReservedAt(nowIst());
                }
                rpcRepository.save(enrollment);
            }

            RpcPaymentResponse response = RpcPaymentResponse.builder()
                    .enrollmentId(enrollmentId)
                    .razorpayOrderId(orderId)
                    .keyId(razorpayKeyId)
                    .amount(paise)
                    .currency("INR")
                    .paymentStatus(enrollment.getPaymentStatus().name())
                    .enrollmentStatus(enrollment.getStatus().name())
                    .build();

            return success(200, "Razorpay order created", response);
        } catch (Exception e) {
            log.error("Razorpay order creation failed", e);
            return error(500, "Unable to create payment order");
        }
    }

    @Override
    @Transactional
    public ApiResponseDto<?> verifyPayment(RpcPaymentVerifyRequest request) {
        // Row lock: payment and the seat-hold clean-up job can never change this student at the same time
        RpcEnroll enrollment = rpcRepository.findByEnrollmentIdForUpdate(request.getEnrollmentId()).orElse(null);
        if (enrollment == null) {
            return error(404, "RPC enrollment not found");
        }

        boolean alreadyPaid = enrollment.getPaymentStatus() == PaymentStatus.SUCCESS;

        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", request.getRazorpayOrderId());
            attributes.put("razorpay_payment_id", request.getRazorpayPaymentId());
            attributes.put("razorpay_signature", request.getRazorpaySignature());
            boolean verified = Utils.verifyPaymentSignature(attributes, getRazorpayKeySecret());
            if (!verified) {
                // a wrong signature from anyone must never undo a payment that already succeeded
                if (!alreadyPaid) {
                    enrollment.setPaymentStatus(PaymentStatus.FAILED);
                    rpcRepository.save(enrollment);
                }
                return error(400, "Payment verification failed");
            }

            RpcPayment payment = paymentRepository.findByRazorpayOrderId(request.getRazorpayOrderId()).orElse(null);
            if (payment == null && !alreadyPaid && request.getRazorpayOrderId().equals(enrollment.getRazorpayOrderId())) {
                // Order made just before this version went live, when the fee was fixed
                payment = RpcPayment.builder()
                        .enrollmentId(enrollment.getEnrollmentId()).type("FULL")
                        .amount(com.vayurathaEcom.vayuecom.service.rpto.RptoService.DEFAULT_FEE)
                        .status(RpcPayment.CREATED).razorpayOrderId(request.getRazorpayOrderId()).build();
            }
            if (payment == null || !payment.getEnrollmentId().equals(enrollment.getEnrollmentId())) {
                return error(400, "Invalid Razorpay order");
            }

            Boolean addOnSlotConfirmed = null;
            // The app may send the same payment twice: count it once
            if (!RpcPayment.PAID.equals(payment.getStatus())) {
                payment.setStatus(RpcPayment.PAID);
                payment.setRazorpayPaymentId(request.getRazorpayPaymentId());
                payment.setPaidAt(nowIst());
                paymentRepository.save(payment);

                BigDecimal before = alreadyPaid && enrollment.getAmountPaid() != null ? enrollment.getAmountPaid() : BigDecimal.ZERO;
                enrollment.setAmountPaid(before.add(payment.getAmount()));
                // First payment with a coupon: the lower fee is the fee, even if another unpaid order changed it
                var coupon = promoCoupons.markPaid(request.getRazorpayOrderId(), request.getRazorpayPaymentId(),
                        enrollment.getEnrollmentId());
                if (!alreadyPaid && payment.getFee() != null) {
                    enrollment.setTotalFee(payment.getFee());
                } else if (!alreadyPaid && coupon.isPresent()) { // order made before the fee was saved with it
                    enrollment.setTotalFee(coupon.get().getFinalAmount());
                } else if (!alreadyPaid && enrollment.getRpto() != null && enrollment.getRpto().getFee() != null) {
                    enrollment.setTotalFee(enrollment.getRpto().getFee());
                }
                if (enrollment.getTotalFee() == null) {
                    enrollment.setTotalFee(payment.getAmount());
                }

                // The first payment confirms the seat. A balance payment changes the money only.
                if (!alreadyPaid) {
                    enrollment.setRazorpayOrderId(request.getRazorpayOrderId());
                    enrollment.setRazorpayPaymentId(request.getRazorpayPaymentId());
                    enrollment.setRazorpaySignature(request.getRazorpaySignature());
                    enrollment.setPaymentStatus(PaymentStatus.SUCCESS);
                    enrollment.setSlotReservedAt(null);
                    enrollment.setStatus(enrollment.getBatchSlot() != null
                            ? EnrollmentStatus.ENROLLED
                            : EnrollmentStatus.PAYMENT_APPROVED);
                }
                var course = courseBatches.confirmAddOn(payment.getAddOnEnrollmentId(), payment.getAddOnAmount(), payment.getAddOnFee(),
                        request.getRazorpayOrderId(), request.getRazorpayPaymentId(), request.getRazorpaySignature());
                if (course != null) {
                    enrollment.setAddOnCourse(course.getCourse().getCourseName() + " (" + course.getEnrollmentId() + ")"
                            + (course.getComboName() == null ? "" : ", combo: " + course.getComboName()));
                    addOnSlotConfirmed = course.getBatchSlot() != null;
                }
                rpcRepository.save(enrollment);
            }

            boolean slotConfirmed = enrollment.getBatchSlot() != null;
            RpcPaymentVerifyResponse data = RpcPaymentVerifyResponse.builder()
                    .enrollmentId(enrollment.getEnrollmentId())
                    .slotConfirmed(slotConfirmed)
                    .addOnSlotConfirmed(addOnSlotConfirmed)
                    .amountPaid(enrollment.getAmountPaid())
                    .balance(enrollment.getBalance())
                    .build();

            return success(
                    200,
                    slotConfirmed
                            ? "Payment verified successfully. Your batch is confirmed."
                            : "Payment verified successfully. Please select your batch.",
                    data
            );
        } catch (Exception e) {
            log.error("Payment verification error", e);
            return error(500, "Unable to verify payment");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getMyBookings() {
        List<RpcEnroll> mine = rpcRepository.findMyPaid(
                accessGuard.requireMobileUserId(), accessGuard.mobileEmail(), PaymentStatus.SUCCESS);
        java.util.Map<Long, String> names = rpcBatchNamer.namesFor(mine.stream()
                .map(RpcEnroll::getBatchSlot).filter(java.util.Objects::nonNull).toList());
        return success(200, "My RPC bookings", mine.stream().map(e -> {
            RpcBatchSlot slot = e.getBatchSlot();
            return new com.vayurathaEcom.vayuecom.DTO.rpto.RptoDtos.MyRpcBooking(
                    e.getEnrollmentId(), e.getUsername(), e.getStatus().name(), e.getTotalFee(), e.getAmountPaid(), e.getBalance(),
                    slot == null ? null : slot.getId(),
                    slot == null ? null : names.get(slot.getId()),
                    slot == null ? null : slot.getBatchDate(),
                    e.getRpto() == null ? null : com.vayurathaEcom.vayuecom.service.rpto.RptoService.view(e.getRpto(), 0, null));
        }).toList());
    }

    /** Booked from another customer's account. Old bookings have no account; staff are not limited. */
    private boolean someoneElses(RpcEnroll enrollment) {
        return accessGuard.isMobileUser() && enrollment.getUserId() != null && !enrollment.getUserId().equals(accessGuard.mobileUserId());
    }

    private boolean isMine(RpcEnroll enrollment) {
        Long me = accessGuard.mobileUserId();
        if (me == null) return false;
        return enrollment.getUserId() != null
                ? me.equals(enrollment.getUserId())
                : enrollment.getEmail() != null && enrollment.getEmail().equalsIgnoreCase(accessGuard.mobileEmail());
    }

    private static java.time.LocalDateTime nowIst() {
        return java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"));
    }

    @Override
    public ApiResponseDto<?> getAvailableSlots(Long rptoId) {
        Rpto rpto = rptoService.resolve(rptoId);
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        List<RpcBatchSlot> slots = slotRepository.findByRpto_IdAndBatchDateGreaterThanEqualAndStatusOrderByBatchDateAsc(
                rpto.getId(), today, SlotStatus.AVAILABLE
        );

        java.util.Map<Long, String> names = rpcBatchNamer.namesFor(slots);

        List<RpcSlotResponse> response = slots.stream().map(slot ->
                RpcSlotResponse
                        .builder()
                        .id(slot.getId())
                        .batchName(names.get(slot.getId()))
                        .batchDate(slot.getBatchDate())
                        .batchDay(slot.getBatchDay().name())
                        .maxStudents(slot.getMaxStudents())
                        .bookedStudents(slot.getBookedStudents())
                        .availableSeats(slot.getMaxStudents() - slot.getBookedStudents())
                        .status(slot.getStatus().name())
                        .build()).toList();
        return success(
                200,
                "Available RPC slots",
                response
        );
    }

    @Override
    @Transactional
    public ApiResponseDto<?> selectSlot(String enrollmentId, RpcSlotSelectionRequest request) {
        if (rpcRepository.findByEnrollmentId(enrollmentId).filter(this::someoneElses).isPresent()) {
            return error(404, "RPC enrollment not found");
        }
        return rpcBatchService.reserveSlotForStudent(enrollmentId, request.getSlotId());
    }

    private String getRazorpayKeySecret() {
        if (razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            throw new RuntimeException("RAZORPAY_KEY_SECRET is not configured");
        }
        return razorpayKeySecret;
    }

    private ApiResponseDto<?> success(int status, String message, Object data) {
        return ApiResponseDto.builder()
                .statusCode(status)
                .success(true)
                .message(message)
                .data(data)
                .build();
    }

    private ApiResponseDto<?> error(int status, String message) {
        return ApiResponseDto.builder()
                .statusCode(status)
                .success(false)
                .message(message)
                .data(null)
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

        // Filter-based export (archived leads are left out)
        java.util.Set<Long> archivedIds = archivedRecordRepository
                .findByLeadType(com.vayurathaEcom.vayuecom.enums.LeadType.RPC)
                .stream()
                .map(com.vayurathaEcom.vayuecom.enitity.ArchivedRecord::getEntityId)
                .collect(java.util.stream.Collectors.toSet());
        return repository.findAll(
                        RpcSpecification.search(request)).stream()
                .filter(e -> !archivedIds.contains(e.getId()))
                .toList();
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

    private List<EnrollmentResponse> mapToResponse(List<RpcEnroll> enrollments) {
        return enrollments.stream()
                .map(EnrollmentMapper::toResponse)
                .toList();
    }

    private PageResponse<EnrollmentResponse> buildPageResponse(Page<RpcEnroll> page) {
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

    private ApiResponseDto<?> buildSuccessResponse(Page<RpcEnroll> page) {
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
