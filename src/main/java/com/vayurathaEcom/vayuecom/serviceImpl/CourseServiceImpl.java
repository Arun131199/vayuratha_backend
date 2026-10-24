package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.*;
import com.vayurathaEcom.vayuecom.enitity.*;
import com.vayurathaEcom.vayuecom.enums.*;
import com.vayurathaEcom.vayuecom.repository.*;
import com.vayurathaEcom.vayuecom.service.CertificateGeneratorService;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.service.CourseService;
import com.vayurathaEcom.vayuecom.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import com.vayurathaEcom.vayuecom.DTO.request.PaymentOrderRequest;
import com.vayurathaEcom.vayuecom.DTO.request.PaymentVerifyRequest;
import com.vayurathaEcom.vayuecom.DTO.response.PaymentOrderResponse;
import com.vayurathaEcom.vayuecom.enums.PaymentStatus;
import com.vayurathaEcom.vayuecom.service.PaymentService;

@Service
@Slf4j
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {
    private final CoursesRepository courseRepo;
    private final CourseEnrollmentRepository enrollRepo;
    private final ArchivedRecordRepository archivedRecordRepository;
    private final WishlistRepository wishlistRepo;
    private final CartRepository cartRepo;
    private final CloudinaryService cloudinaryService;
    private final CloudinaryServiceImpl cloudinaryServiceImpl;
    private final EmailService emailService;
    private final StudentRepository studentRepository;
    private final CertificateGeneratorService certificateGeneratorService;
    private final FileExportImportService fileService;
    private final com.vayurathaEcom.vayuecom.repository.UserRepository pushUserRepository;
    private final com.vayurathaEcom.vayuecom.service.ExpoPushService expoPushService;
    private final CourseBatchSlotRepository batchSlotRepo;
    private final com.vayurathaEcom.vayuecom.service.PaymentService paymentService;
    private static final String DEFAULT_PLACEHOLDER_IMAGE ="https://via.placeholder.com/400x300.png?text=No+Image";

    private static final String FOLDER = "courses";

    @Override
    @Transactional
    public ApiResponseDto<?> createCourse(
            CourseRequestDTO dto,
            MultipartFile courseImage,
            List<MultipartFile> media
    ) {

        if (courseRepo.existsByCourseName(dto.getCourseName())) {
            return error(409, "Course name already exists");
        }

        if (courseRepo.existsByCourseCode(dto.getCourseCode())) {
            return error(409, "Course code already exists");
        }

        String imageUrl = null;
        if (courseImage != null && !courseImage.isEmpty()) {
            imageUrl = cloudinaryService.uploadFile(courseImage, FOLDER);
        }

        List<String> mediaUrls = (media != null && !media.isEmpty())
                ? cloudinaryService
                  .uploadFiles(media, FOLDER)
                : List.of();

        String courseId = generateCourseId();

        CoursesEntity entity = CoursesEntity.builder()
                .courseId(courseId)
                .courseName(dto.getCourseName())
                .courseCode(dto.getCourseCode())
                .courseDescription(
                        dto.getCourseDescription())
                .courseImage(imageUrl)
                .coursePrice(dto.getCoursePrice())
                .courseCategory(dto.getCourseCategory())
                .courseDuration(dto.getCourseDuration())
                .courseHighlights(
                        dto.getCourseHighlights())
                .courseLearnContent(
                        dto.getCourseLearnContent())
                .courseMedia(mediaUrls)
                .instructor(dto.getInstructor())
                .maxStudents(
                        dto.getMaxStudents() != null
                                ? dto.getMaxStudents() : 30)
                .courseStatus(CourseStatus.ACTIVE)
                .build();

        setCourseSchedules(entity, dto.getCourseSchedule());

        CoursesEntity saved = courseRepo.save(entity);
        log.info("Course created: {}", courseId);

        return success(201, "Course created successfully", toCourseResponse(saved, null));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateCourse(
            Long id,
            CourseRequestDTO dto,
            MultipartFile newImage,
            List<MultipartFile> newMedia
    ) {

        CoursesEntity course = courseRepo.findById(id).orElse(null);

        if (course == null) {
            return error(404, "Course not found");
        }

        if (newImage != null && !newImage.isEmpty()) {
            if (course.getCourseImage() != null) {
                cloudinaryService.deleteFile(cloudinaryServiceImpl.extractPublicId(course.getCourseImage()));
            }
            course.setCourseImage(cloudinaryService.uploadFile(newImage, FOLDER));
        }

        if (newMedia != null && !newMedia.isEmpty()) {
            if (course.getCourseMedia() != null && !course.getCourseMedia().isEmpty()) {
                List<String> oldIds = course.getCourseMedia().stream().map(cloudinaryServiceImpl
                                        ::extractPublicId)
                                .filter(Objects::nonNull)
                                .toList();
                cloudinaryService.deleteFiles(oldIds);
            }
            course.setCourseMedia(cloudinaryService.uploadFiles(newMedia, FOLDER));
        }

        course.setCourseName(dto.getCourseName());
        course.setCourseCode(dto.getCourseCode());
        course.setCourseDescription(
                dto.getCourseDescription());
        course.setCoursePrice(dto.getCoursePrice());
        course.setCourseCategory(
                dto.getCourseCategory());
        course.setCourseDuration(
                dto.getCourseDuration());
        setCourseSchedules(course, dto.getCourseSchedule());
        course.setCourseHighlights(
                dto.getCourseHighlights());
        course.setCourseLearnContent(
                dto.getCourseLearnContent());
        course.setInstructor(dto.getInstructor());

        CoursesEntity updated =
                courseRepo.save(course);

        log.info("Course updated: {}",
                updated.getCourseId());

        return success(200,
                "Course updated successfully",
                toCourseResponse(updated, null));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteCourse(Long id) {

        CoursesEntity course =
                courseRepo.findById(id).orElse(null);

        if (course == null) {
            return error(404, "Course not found");
        }

        // Cloudinary delete
        if (course.getCourseImage() != null) {
            cloudinaryService.deleteFile(
                    cloudinaryServiceImpl.extractPublicId(
                            course.getCourseImage()));
        }
        if (course.getCourseMedia() != null) {
            cloudinaryService.deleteFiles(
                    course.getCourseMedia().stream()
                            .map(cloudinaryServiceImpl
                                    ::extractPublicId)
                            .filter(Objects::nonNull)
                            .toList());
        }

        courseRepo.delete(course);

        log.info("Course deleted: {}",
                course.getCourseId());

        return success(200,
                "Course '" + course.getCourseName() +
                        "' deleted successfully", null);
    }

    @Override
    public ApiResponseDto<?> getAllCourses(Long userId) {
        List<CoursesEntity> courses = courseRepo.findAll().stream()
                .sorted(java.util.Comparator.comparing(CoursesEntity::getId))
                .filter(c -> c.getCourseStatus() == CourseStatus.ACTIVE)
                .toList();
        if (courses.isEmpty()) {
            return error(404, "No courses found");
        }
        List<CourseResponse> response = courses.stream()
                        .map(c -> toCourseResponse(
                                c, userId))
                        .toList();
        return success(200, "Courses fetched: " + courses.size(), response);
    }

    @Override
    public ApiResponseDto<?> getCourseById(Long id, Long userId) {
        CoursesEntity course = courseRepo.findById(id).orElse(null);
        if (course == null || course.getCourseStatus() != CourseStatus.ACTIVE) {
            return error(404, "Course not found");
        }
        return success(200, "Course found", toCourseResponse(course, userId));
    }


    @Override
    @Transactional
    public ApiResponseDto<?> enroll(CourseEnrollmentRequestDTO dto) {
        CoursesEntity course = courseRepo.findById(dto.getCourseId()).orElse(null);
        if (course == null) {
            return error(404, "Course not found");
        }

        if (course.getCourseStatus() != CourseStatus.ACTIVE) {
            return error(400, "This course is not open for enrollment");
        }

        // An app user can only enroll himself
        Long callerId = resolveCallerUserId();
        if (callerId != null) {
            if (dto.getUserId() != null && !callerId.equals(dto.getUserId())) {
                return error(403, "You can only enroll yourself");
            }
            dto.setUserId(callerId);
        }

        CourseEnrollment existing = dto.getUserId() == null
                ? null
                : enrollRepo.findByUserIdAndCourseId(dto.getUserId(), dto.getCourseId()).orElse(null);

        if (existing != null) {
            if (existing.getStatus() == EnrollmentStatus.REJECTED
                    || existing.getStatus() == EnrollmentStatus.DROPPED) {
                return error(409, "Your earlier enrollment for '"
                        + course.getCourseName() + "' was closed. Please contact support.");
            }
            if (existing.getPaymentStatus() == com.vayurathaEcom.vayuecom.enums.PaymentStatus.SUCCESS) {
                return error(409, "Already enrolled in '" + course.getCourseName() + "'");
            }

            // Earlier attempt was never paid: continue with the same enrollment
            existing.setFullName(dto.getFullName());
            existing.setEmail(dto.getEmail());
            existing.setMobile(dto.getMobile());
            enrollRepo.save(existing);
            return success(200,
                    "Enrollment already started. Select a batch to continue.",
                    toEnrollmentResponse(existing));
        }

        long count = enrollRepo.count() + 1;
        String enrollmentId;
        do {
            enrollmentId = String.format("CE%04d", count);
            count++;
        } while (enrollRepo.findByEnrollmentId(enrollmentId).isPresent());

        // Payment comes AFTER the batch is chosen (see CourseBatchService), so a new
        // enrollment always starts unpaid and without a batch.
        CourseEnrollment enrollment =
                CourseEnrollment.builder()
                        .enrollmentId(enrollmentId)
                        .userId(dto.getUserId())
                        .fullName(dto.getFullName())
                        .email(dto.getEmail())
                        .mobile(dto.getMobile())
                        .course(course)
                        .progressPercent(0)
                        .status(EnrollmentStatus.PAYMENT_PENDING)
                        .paymentStatus(com.vayurathaEcom.vayuecom.enums.PaymentStatus.PENDING)
                        .build();

        enrollRepo.save(enrollment);

        log.info("Enrollment started: {} → {}",
                enrollmentId, course.getCourseId());

        return success(201,
                "Enrollment created for '" +
                        course.getCourseName() +
                        "'. Select a batch to continue.",
                toEnrollmentResponse(enrollment));
    }

    // Logged-in app user (null for admin / company users, who are not in the users table)
    private Long resolveCallerUserId() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null) {
            return null;
        }
        return pushUserRepository.findByEmail(auth.getName())
                .map(com.vayurathaEcom.vayuecom.enitity.User::getId)
                .orElse(null);
    }

    @Override
    public ApiResponseDto<?> getEnrollmentById(Long id) {
        return enrollRepo.findById(id).<ApiResponseDto<?>>map(e -> success(
                        200, "Enrollment found", toEnrollmentResponse(e)))
                .orElseGet(() -> error(404, "Enrollment not found"));
    }

    @Override
    public ApiResponseDto<?> getAllEnrollments() {
        Set<Long> archivedIds = new HashSet<>(archivedRecordRepository.findByLeadType(LeadType.COURSE)
                .stream()
                .map(ArchivedRecord::getEntityId)
                .toList());

        List<CourseEnrollment> list = enrollRepo.findAll().stream()
                .filter(enrollment -> !archivedIds.contains(enrollment.getId()))
                .sorted(java.util.Comparator.comparing(CourseEnrollment::getId))
                .toList();

        if (list.isEmpty()) {
            return error(404,
                    "No enrollments found");
        }

        return success(200,
                "Enrollments: " + list.size(),
                list.stream()
                        .map(this::toEnrollmentResponse)
                        .toList());
    }

    @Override
    public ApiResponseDto<?> getArchivedEnrollments() {
        List<Long> archivedIds = archivedRecordRepository.findByLeadType(LeadType.COURSE)
                .stream()
                .map(ArchivedRecord::getEntityId)
                .toList();

        List<CourseEnrollmentResponse> enrollments = enrollRepo.findAllById(archivedIds).stream()
                .sorted(java.util.Comparator.comparing(CourseEnrollment::getId))
                .map(this::toEnrollmentResponse)
                .toList();

        return success(200, "Archived enrollments: " + enrollments.size(), enrollments);
    }

    @Override
    public ApiResponseDto<?> getUserEnrollments(Long userId) {

        List<CourseEnrollment> list = enrollRepo.findByUserId(userId);

        if (list.isEmpty()) {
            return success(200, "No enrollments found", List.of());
        }

        return success(200,
                "User enrollments: " + list.size(),
                list.stream()
                        .map(this::toEnrollmentResponse)
                        .toList());
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateProgress(Long userId, Long courseId, UpdateProgressRequest request) {
        CourseEnrollment enrollment = enrollRepo.findByUserIdAndCourseId(userId, courseId).orElse(null);
        if (enrollment == null) {
            return error(404, "Enrollment not found");
        }
        int oldProgress = enrollment.getProgressPercent();
        enrollment.setProgressPercent(request.getProgressPercent());
        if (request.getProgressPercent() == 100 && oldProgress < 100) {
            enrollment.setStatus(EnrollmentStatus.ENROLLED);
            enrollment.setCompletedAt(LocalDateTime.now());
            String certUrl = generateCertificate(enrollment);
            enrollment.setCertificateUrl(certUrl);
            enrollment.setCertificateIssuedAt(LocalDateTime.now());
            log.info("Certificate issued: {}", enrollment.getEnrollmentId());
        }

        enrollRepo.save(enrollment);

        return success(200,
                "Progress updated to " +
                        request.getProgressPercent() + "%",
                toEnrollmentResponse(enrollment));
    }

    @Override
    public ApiResponseDto<?> getUserCertificates(Long userId) {

        List<CourseEnrollment> completed =
                enrollRepo
                        .findByUserIdAndCertificateUrlIsNotNull(
                                userId);

        if (completed.isEmpty()) {
            return success(200,
                    "No certificates yet",
                    List.of());
        }

        List<CertificateResponse> certs =
                completed.stream()
                        .map(e -> CertificateResponse
                                .builder()
                                .enrollmentId(
                                        e.getEnrollmentId())
                                .studentName(e.getFullName())
                                .courseName(
                                        e.getCourse()
                                                .getCourseName())
                                .courseCode(
                                        e.getCourse()
                                                .getCourseCode())
                                .certificateUrl(
                                        e.getCertificateUrl())
                                .completedAt(
                                        e.getCompletedAt())
                                .issuedAt(
                                        e.getCertificateIssuedAt())
                                .build())
                        .toList();

        return success(200,
                "Certificates: " + certs.size(), certs);
    }

    @Override
    public ApiResponseDto<?> getUserCourseSummary(Long userId) {

        List<CourseEnrollment> enrollments = enrollRepo.findByUserId(userId);
        List<CourseEnrollment> certs = enrollRepo.findByUserIdAndCertificateUrlIsNotNull(userId);
        long wishlistCount = wishlistRepo.countByUserId(userId);
        long cartCount = cartRepo.countByUserId(userId);
        Map<String, Object> summary = new HashMap<>();
        summary.put("userId", userId);
        summary.put("enrolledCourses",
                enrollments.stream()
                        .map(this::toEnrollmentResponse)
                        .toList());
        summary.put("enrolledCount",
                enrollments.size());
        summary.put("completedCount",
                certs.size());
        summary.put("certificates",
                certs.stream()
                        .map(e -> CertificateResponse
                                .builder()
                                .enrollmentId(
                                        e.getEnrollmentId())
                                .studentName(e.getFullName())
                                .courseName(
                                        e.getCourse()
                                                .getCourseName())
                                .courseCode(
                                        e.getCourse()
                                                .getCourseCode())
                                .certificateUrl(
                                        e.getCertificateUrl())
                                .completedAt(
                                        e.getCompletedAt())
                                .issuedAt(
                                        e.getCertificateIssuedAt())
                                .build())
                        .toList());
        summary.put("wishlistCount", wishlistCount);
        summary.put("cartCount", cartCount);

        return success(200,
                "Summary fetched", summary);
    }

    @Override
    public ApiResponseDto<?> getCourseStats() {
        long totalCourses = courseRepo.count();
        long activeCourses = courseRepo.findByCourseStatus(CourseStatus.ACTIVE).size();
        long comingSoonCourses = courseRepo.findByCourseStatus(CourseStatus.COMING_SOON).size();
        long totalEnrollments = enrollRepo.count();

        Map<String, Long> stats = new HashMap<>();
        stats.put("totalCourses", totalCourses);
        stats.put("activeCourses", activeCourses);
        stats.put("comingSoonCourses", comingSoonCourses);
        stats.put("totalEnrollments", totalEnrollments);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Course stats fetched successfully")
                .data(stats)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateCourseStatus(Long id, CourseStatus status) {
        CoursesEntity course = courseRepo.findById(id).orElse(null);
        if (course == null) {
            return error(404, "Course not found");
        }
        course.setCourseStatus(status);
        courseRepo.save(course);
        log.info("Course status updated: {} -> {}", course.getCourseId(), status);
        return success(200, "Course status updated to " + status, toCourseResponse(course, null));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> archiveCourse(Long id) {
        CoursesEntity course = courseRepo.findById(id).orElse(null);
        if (course == null) {
            return error(404, "Course not found");
        }
        course.setCourseStatus(CourseStatus.ARCHIVED);
        courseRepo.save(course);
        log.info("Course archived: {}", course.getCourseId());
        return success(200, "Course archived successfully", null);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> restoreCourse(Long id) {
        CoursesEntity course = courseRepo.findById(id).orElse(null);
        if (course == null) {
            return error(404, "Course not found");
        }
        course.setCourseStatus(CourseStatus.ACTIVE);
        courseRepo.save(course);
        log.info("Course restored: {}", course.getCourseId());
        return success(200, "Course restored successfully", toCourseResponse(course, null));
    }

    @Override
    public ApiResponseDto<?> getArchivedCourses() {
        List<CoursesEntity> courses = courseRepo.findByCourseStatus(CourseStatus.ARCHIVED);

        List<CourseResponse> response = courses.stream()
                .map(c -> toCourseResponse(c, null))
                .toList();

        return success(200, "Archived courses: " + response.size(), response);
    }

    @Override
    public ImportResult<CoursesEntity> importCourses(MultipartFile file) {

        GenericImporter.RowMapper<CoursesEntity> mapper = new GenericImporter.RowMapper<>() {
            @Override
            public CoursesEntity mapExcelRow(Row row, int rowNum) throws Exception {
                return parseCourseRow(rowNum,
                        getCellStr(row, 0), // Course Name
                        getCellStr(row, 1), // Course Code
                        getCellStr(row, 2), // Description
                        getCellStr(row, 3), // Price
                        getCellStr(row, 4), // Category
                        getCellStr(row, 5), // Duration
                        getCellStr(row, 6), // Highlights
                        getCellStr(row, 7)  // Learn Content
                );
            }

            @Override
            public CoursesEntity mapCsvRow(String[] cols, int rowNum) throws Exception {
                return parseCourseRow(rowNum,
                        getCol(cols, 0),
                        getCol(cols, 1),
                        getCol(cols, 2),
                        getCol(cols, 3),
                        getCol(cols, 4),
                        getCol(cols, 5),
                        getCol(cols, 6),
                        getCol(cols, 7)
                );
            }

            private String getCol(String[] cols, int i) {
                return i < cols.length ? cols[i].trim() : "";
            }
        };

        GenericImporter.DuplicateChecker<CoursesEntity> checker = (item, existing) -> {
            if (courseRepo.existsByCourseName(item.getCourseName())) {
                return "Course name already exists in DB: " + item.getCourseName();
            }
            if (courseRepo.existsByCourseCode(item.getCourseCode())) {
                return "Course code already exists in DB: " + item.getCourseCode();
            }
            for (CoursesEntity e : existing) {
                if (e.getCourseName().equalsIgnoreCase(item.getCourseName())) {
                    return "Duplicate course name in file: " + item.getCourseName();
                }
                if (e.getCourseCode().equalsIgnoreCase(item.getCourseCode())) {
                    return "Duplicate course code in file: " + item.getCourseCode();
                }
            }
            return null;
        };

        ImportResult<CoursesEntity> result = fileService.importFile(file, mapper, checker);

        if (!result.getSuccessItems().isEmpty()) {
            java.util.Set<String> usedIds = new java.util.HashSet<>();
            List<CoursesEntity> withIds = result.getSuccessItems().stream()
                    .map(entity -> {
                        String newId = generateCourseId(usedIds);
                        usedIds.add(newId);
                        entity.setCourseId(newId);
                        return entity;
                    })
                    .toList();
            courseRepo.saveAll(withIds);
            log.info("Imported {} courses", result.getSuccessCount());
        }

        return result;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public ApiResponseDto<?> updateEnrollmentStatus(Long id, com.vayurathaEcom.vayuecom.enums.EnrollmentStatus status, String remarks) {
        CourseEnrollment enrollment = enrollRepo.findById(id).orElse(null);

        if (enrollment == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Enrollment not found")
                    .build();
        }

        EnrollmentStatus oldStatus = enrollment.getStatus();
        enrollment.setStatus(status);
        if (remarks != null && !remarks.isBlank()) {
            enrollment.setAdminNotes(remarks);
        }
        enrollRepo.save(enrollment);
        if (oldStatus != status && enrollment.getUserId() != null) {
            pushUserRepository.findById(enrollment.getUserId())
                    .ifPresent(user ->
                            expoPushService.sendPushNotification(
                                    user.getPushToken(),
                                    "Course Update",
                                    "Your enrollment "
                                            + enrollment.getEnrollmentId()
                                            + " is now "
                                            + status.name().replace("_", " "),
                                    java.util.Map.of(
                                            "type", "COURSE_STATUS",
                                            "id", enrollment.getEnrollmentId()
                                    )
                            )
                    );
        }

        try {
            emailService.sendEmail(
                    enrollment.getEmail(),
                    "Course Status Update — " + enrollment.getCourse().getCourseName(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.statusUpdate(enrollment.getFullName(), enrollment.getEnrollmentId(), status.name())
            );
        } catch (Exception e) {
            log.error("Failed to send course-status email: {}", e.getMessage());
        }

        if (status == EnrollmentStatus.ENROLLED && oldStatus != EnrollmentStatus.ENROLLED) {
            createStudentFromCourseEnrollment(enrollment);
        }

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Enrollment status updated successfully")
                .data(toEnrollmentResponse(enrollment))
                .build();
    }

    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void createStudentFromCourseEnrollment(CourseEnrollment enrollment) {
        if (studentRepository.existsByEmail(enrollment.getEmail())) {
            log.info("Student already exists for email {}, skipping auto-create", enrollment.getEmail());
            return;
        }

        long count = studentRepository.count() + 1;
        String studentId;
        do {
            studentId = String.format("STU%03d", count);
            count++;
        } while (studentRepository.existsByStudentId(studentId));

        Student student = Student.builder()
                .studentId(studentId)
                .fullName(enrollment.getFullName())
                .email(enrollment.getEmail())
                .mobile(enrollment.getMobile())
                .emergencyContact(enrollment.getMobile())
                .notes("Auto-created from course enrollment #" + enrollment.getEnrollmentId())
                .course(enrollment.getCourse())
                .progressPercent(enrollment.getProgressPercent() != null ? enrollment.getProgressPercent() : 0)
                .archived(false)
                .build();

        studentRepository.save(student);
        log.info("Student auto-created from course enrollment: {} -> {}", enrollment.getEnrollmentId(), studentId);
    }

    @Override
    public java.io.ByteArrayInputStream exportEnrollments(com.vayurathaEcom.vayuecom.enums.ExportType exportType) {
        if (exportType == null) {
            throw new RuntimeException("ExportType is required (EXCEL,CSV,PDF)");
        }
        List<CourseEnrollment> data = enrollRepo.findAll().stream()
                .sorted(java.util.Comparator.comparing(CourseEnrollment::getId))
                .toList();
        return fileService.export(
                data,
                exportType,
                "Vayuratha Private Limited",
                "Course Enrollments Report",
                CourseEnrollment.class);
    }


    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getAvailableBatches(Long courseId) {

        CoursesEntity course = courseRepo.findById(courseId)
                .orElse(null);

        if (course == null) {
            return error(404, "Course not found");
        }

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        List<Map<String, Object>> batches = batchSlotRepo
                        .findByCourse_IdAndStartDateGreaterThanEqualAndStatusOrderByStartDateAsc(
                                courseId, today, SlotStatus.AVAILABLE)
                        .stream()
                        .map(slot -> {
                            long activeHolds =
                                    enrollRepo.findByBatchSlot_IdOrderByEnrolledAtAsc(slot.getId())
                                            .stream()
                                            .filter(e ->
                                                    e.getStatus() == EnrollmentStatus.PENDING
                                                            && e.getPaymentStatus() == PaymentStatus.PENDING
                                                            && e.getSlotReservedAt() != null
                                                            && e.getSlotReservedAt().isAfter(now))
                                            .count();

                            int availableSeats = Math.max(0,
                                    slot.getMaxStudents()
                                            - slot.getBookedStudents()
                                            - (int) activeHolds
                            );

                            Map<String, Object> item = new java.util.LinkedHashMap<>();
                            item.put("slotId", slot.getId());
                            item.put("batchName", "Batch " + slot.getStartDate());
                            item.put("batchDate", slot.getStartDate());
                            item.put("maxStudents", slot.getMaxStudents());
                            item.put("bookedStudents", slot.getBookedStudents());
                            item.put("heldSeats", activeHolds);
                            item.put("availableSeats", availableSeats);
                            item.put("available", availableSeats > 0);

                            return item;
                        })
                        .toList();

        return success(200, "Available course batches", batches);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> selectBatch(String enrollmentId, Long batchSlotId) {
        CourseEnrollment enrollment = enrollRepo.findByEnrollmentId(enrollmentId).orElse(null);
        if (enrollment == null) {
            return error(404, "Course enrollment not found");
        }
        if (enrollment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            return error(409, "Payment is already completed");
        }
        CourseBatchSlot slot = batchSlotRepo.findSlotForUpdate(batchSlotId).orElse(null);
        if (slot == null) {
            return error(404, "Batch slot not found");
        }
        if (!slot.getCourse().getId().equals(enrollment.getCourse().getId())) {
            return error(400, "Selected batch does not belong to this course");
        }

        if (slot.getStartDate().isBefore(LocalDate.now())) {
            return error(400, "Cannot select a past batch");
        }

        LocalDateTime now = LocalDateTime.now();

        long activeHolds = enrollRepo.findByBatchSlot_IdOrderByEnrolledAtAsc(slot.getId())
                .stream()
                .filter(e ->
                        !e.getEnrollmentId().equals(enrollmentId)
                                && e.getStatus() == EnrollmentStatus.PENDING
                                && e.getPaymentStatus() == PaymentStatus.PENDING
                                && e.getSlotReservedAt() != null
                                && e.getSlotReservedAt().isAfter(now))
                .count();

        if (slot.getBookedStudents() + activeHolds >= slot.getMaxStudents()) {
            return error(409, "This batch is full. Please select another batch");
        }

        enrollment.setBatchSlot(slot);
        enrollment.setSlotReservedAt(now.plusMinutes(15));

        enrollRepo.save(enrollment);

        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("enrollmentId", enrollmentId);
        data.put("slotId", slot.getId());
        data.put("batchName", "Batch " + slot.getStartDate());
        data.put("batchDate", slot.getStartDate());
        data.put("holdUntil", enrollment.getSlotReservedAt());

        return success(200, "Batch selected. Slot held for 15 minutes", data);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> createCoursePaymentOrder(String enrollmentId) {

        CourseEnrollment enrollment = enrollRepo.findByEnrollmentId(enrollmentId).orElse(null);
        if (enrollment == null) {
            return error(404, "Course enrollment not found");
        }

        if (enrollment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            return error(409, "Payment is already completed");
        }

        if (enrollment.getBatchSlot() == null) {
            return error(400, "Please select a batch before payment");
        }

        LocalDateTime now = LocalDateTime.now();

        if (enrollment.getSlotReservedAt() == null
                || !enrollment.getSlotReservedAt().isAfter(now)) {
            return error(409, "Batch hold expired. Please select the batch again");
        }

        CoursesEntity course = enrollment.getCourse();

        if (course.getCoursePrice() == null
                || course.getCoursePrice().signum() <= 0) {
            return error(400, "Invalid course fee");
        }

        PaymentOrderRequest request = PaymentOrderRequest.builder()
                .amount(course.getCoursePrice())
                .paymentType("COURSE")
                .referenceId(enrollmentId)
                .build();

        ApiResponseDto<?> paymentResponse = paymentService.createOrder(request);

        if (paymentResponse == null || !Boolean.TRUE.equals(paymentResponse.isSuccess())) {
            return error(
                    paymentResponse != null && paymentResponse.getStatusCode() != null
                            ? paymentResponse.getStatusCode() : 500,
                    paymentResponse != null
                            ? paymentResponse.getMessage()
                            : "Unable to create payment order"
            );
        }

        if (!(paymentResponse.getData() instanceof PaymentOrderResponse orderData)) {
            return error(500, "Invalid payment order response");
        }

        enrollment.setRazorpayOrderId(orderData.getRazorpayOrderId());
        enrollment.setPaymentStatus(PaymentStatus.PENDING);
        enrollment.setSlotReservedAt(now.plusMinutes(15));
        enrollment.setStatus(EnrollmentStatus.PAYMENT_PENDING);

        enrollRepo.save(enrollment);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("enrollmentId", enrollmentId);
        data.put("courseId", course.getId());
        data.put("courseName", course.getCourseName());
        data.put("razorpayOrderId", orderData.getRazorpayOrderId());
        data.put("keyId", orderData.getKeyId());
        data.put("amount", orderData.getAmount());
        data.put("currency", orderData.getCurrency());
        data.put("paymentStatus", PaymentStatus.PENDING.name());

        return success(200, "Course payment order created", data);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> verifyCoursePayment(String enrollmentId, PaymentVerifyRequest request) {
        CourseEnrollment enrollment = enrollRepo
                .findByEnrollmentId(enrollmentId)
                .orElse(null);

        if (enrollment == null) {
            return error(404, "Course enrollment not found");
        }

        if (enrollment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("enrollmentId", enrollmentId);
            data.put("paymentStatus", PaymentStatus.SUCCESS.name());
            data.put("slotConfirmed",
                    enrollment.getStatus() == EnrollmentStatus.ENROLLED);

            return success(200, "Payment already verified", data);
        }

        if (enrollment.getRazorpayOrderId() == null ||
                !enrollment.getRazorpayOrderId().equals(request.getRazorpayOrderId())) {
            return error(400, "Invalid Razorpay order for this enrollment");
        }

        request.setPaymentType("COURSE");
        request.setReferenceId(enrollmentId);

        ApiResponseDto<?> verification = paymentService.verifyPayment(request);

        if (verification == null
                || !verification.isSuccess()) {
            return error(
                    verification != null && verification.getStatusCode() != null
                            ? verification.getStatusCode() : 400,
                    verification != null
                            ? verification.getMessage()
                            : "Payment verification failed"
            );
        }

        // Signature verified. Record payment before attempting slot confirmation.
        enrollment.setPaymentId(request.getRazorpayPaymentId());
        enrollment.setPaymentReference(request.getRazorpayOrderId());
        enrollment.setPaymentStatus(PaymentStatus.SUCCESS);

        CourseBatchSlot slot = enrollment.getBatchSlot();

        if (slot == null) {
            enrollment.setStatus(EnrollmentStatus.PAYMENT_APPROVED);
            enrollment.setSlotReservedAt(null);
            enrollRepo.save(enrollment);

            return success(200,
                    "Payment received. Please select a batch to complete enrollment.",
                    Map.of(
                            "enrollmentId", enrollmentId,
                            "paymentStatus", PaymentStatus.SUCCESS.name(),
                            "slotConfirmed", false
                    ));
        }

        // Lock the slot row before checking capacity.
        CourseBatchSlot lockedSlot = batchSlotRepo
                .findSlotForUpdate(slot.getId())
                .orElse(null);

        if (lockedSlot == null) {
            enrollment.setStatus(EnrollmentStatus.PAYMENT_APPROVED);
            enrollment.setSlotReservedAt(null);
            enrollRepo.save(enrollment);

            return success(200,
                    "Payment received. Please contact support to confirm your batch.",
                    Map.of(
                            "enrollmentId", enrollmentId,
                            "paymentStatus", PaymentStatus.SUCCESS.name(),
                            "slotConfirmed", false
                    ));
        }

        LocalDateTime now = LocalDateTime.now();

        long otherActiveHolds = enrollRepo
                .findByBatchSlot_IdOrderByEnrolledAtAsc(lockedSlot.getId())
                .stream()
                .filter(e ->
                        !e.getEnrollmentId().equals(enrollmentId)
                                && e.getStatus() == EnrollmentStatus.PENDING
                                && e.getPaymentStatus() == PaymentStatus.PENDING
                                && e.getSlotReservedAt() != null
                                && e.getSlotReservedAt().isAfter(now))
                .count();

        boolean holdStillValid = enrollment.getSlotReservedAt() != null
                && enrollment.getSlotReservedAt().isAfter(now);

        boolean seatAvailable = lockedSlot.getBookedStudents()
                + otherActiveHolds < lockedSlot.getMaxStudents();

        if (!holdStillValid && !seatAvailable) {
            // Payment was received, so do not mark it failed.
            // The student needs another batch or support assistance.
            enrollment.setStatus(EnrollmentStatus.PAYMENT_APPROVED);
            enrollment.setSlotReservedAt(null);
            enrollRepo.save(enrollment);

            return success(200,
                    "Payment received, but this batch is no longer available. Select another batch.",
                    Map.of(
                            "enrollmentId", enrollmentId,
                            "paymentStatus", PaymentStatus.SUCCESS.name(),
                            "slotConfirmed", false
                    ));
        }

        lockedSlot.setBookedStudents(lockedSlot.getBookedStudents() + 1);
        enrollment.setBatchSlot(lockedSlot);
        enrollment.setSlotReservedAt(null);
        enrollment.setStatus(EnrollmentStatus.ENROLLED);

        enrollRepo.save(enrollment);
        batchSlotRepo.save(lockedSlot);

        courseRepo.incrementEnrolledCount(enrollment.getCourse().getId());

        try {
            emailService.sendEmail(
                    enrollment.getEmail(),
                    "Course Enrollment Confirmed — "
                            + enrollment.getCourse().getCourseName(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.courseEnrolled(
                            enrollment.getFullName(),
                            enrollment.getCourse().getCourseName()
                    )
            );
        } catch (Exception e) {
            log.error("Course confirmation email failed: {}", e.getMessage());
        }

        createStudentFromCourseEnrollment(enrollment);

        return success(200, "Payment verified and course enrollment confirmed",
                Map.of(
                        "enrollmentId", enrollmentId,
                        "paymentStatus", PaymentStatus.SUCCESS.name(),
                        "enrollmentStatus", EnrollmentStatus.ENROLLED.name(),
                        "slotConfirmed", true
                ));
    }


    private CoursesEntity parseCourseRow(int rowNum, String courseName, String courseCode,
                                         String description, String priceStr, String category,
                                         String duration, String highlights, String learnContent) {

        if (courseName == null || courseName.isBlank()) {
            throw new RuntimeException("Course Name is required");
        }
        if (courseCode == null || courseCode.isBlank()) {
            throw new RuntimeException("Course Code is required");
        }
        if (description == null || description.isBlank()) {
            throw new RuntimeException("Description is required");
        }
        if (priceStr == null || priceStr.isBlank()) {
            throw new RuntimeException("Price is required");
        }
        if (category == null || category.isBlank()) {
            throw new RuntimeException("Category is required");
        }
        if (duration == null || duration.isBlank()) {
            throw new RuntimeException("Duration is required");
        }

        BigDecimal price;
        try {
            price = new BigDecimal(priceStr.trim());
        } catch (NumberFormatException e) {
            throw new RuntimeException("Invalid price value: " + priceStr);
        }

        return CoursesEntity.builder()
                .courseName(courseName)
                .courseCode(courseCode)
                .courseDescription(description)
                .coursePrice(price)
                .courseCategory(category)
                .courseDuration(duration)
                .courseImage(DEFAULT_PLACEHOLDER_IMAGE)
                .courseHighlights(splitList(highlights))
                .courseLearnContent(splitList(learnContent))
                .courseStatus(CourseStatus.ACTIVE)
                .maxStudents(30)
                .enrolledCount(0)
                .build();
    }

    private List<String> splitList(String value) {
        if (value == null || value.isBlank()) return List.of();
        return java.util.Arrays.stream(value.split("\\|"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String getCellStr(Row row, int col) {
        Cell cell = row.getCell(col, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null) return "";

        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf(cell.getNumericCellValue());
            default -> "";
        };
    }

    private String generateCourseId() {
        return generateCourseId(java.util.Set.of());
    }

    private String generateCourseId(java.util.Set<String> excludeIds) {
        long count = courseRepo.count() + 1;
        String candidate;
        do {
            candidate = String.format("CRS%03d", count);
            count++;
        } while (courseRepo.existsByCourseId(candidate) || excludeIds.contains(candidate));
        return candidate;
    }

    @Override
    public ByteArrayInputStream exportCourses(CourseSearchRequest request) {
        if (request.getExportType() == null) {
            throw new RuntimeException("Export type is required please select one (Excel,Pdf,Csv)");
        }

        List<CoursesEntity> data;
        if (request.getCourseIds() != null && !request.getCourseIds().isEmpty()) {
            data = courseRepo.findByCourseIdIn(request.getCourseIds());
        } else {
            data = courseRepo.findAll().stream()
                    .sorted(java.util.Comparator.comparing(CoursesEntity::getId))
                    .toList();
        }

        if (data.isEmpty()) {
            throw new RuntimeException("No course found to export");
        }

        log.info("Exporting {} courses", data.size());

        return fileService.export(
                data,
                request.getExportType(),
                "Vayuratha Private Limited",
                "Course Report",
                CoursesEntity.class
        );
    }

    private String generateCertificate(CourseEnrollment e) {
        String completionDate = java.time.LocalDate.now().format(
                java.time.format.DateTimeFormatter.ofPattern("dd MMMM yyyy"));

        String url = certificateGeneratorService.generateAndUploadCertificate(
                e.getFullName(),
                e.getCourse().getCourseName(),
                e.getEnrollmentId(),
                completionDate
        );

        return url != null ? url : String.format("https://vayuratha.com/certificates/%s_%s.pdf",
                e.getEnrollmentId(), e.getCourse().getCourseCode());
    }

    public CourseResponse toCourseResponse(CoursesEntity c, Long userId) {
        boolean wishlisted = userId != null && wishlistRepo.existsByUserIdAndServiceEntity_Id(userId, c.getId());
        boolean inCart = userId != null && cartRepo.existsByUserIdAndServiceId(userId, c.getId());
        boolean enrolled = userId != null && enrollRepo.existsByUserIdAndCourseId(userId, c.getId());
        Integer progress = null;
        if (enrolled) {
            progress = enrollRepo
                    .findByUserIdAndCourseId(
                            userId, c.getId())
                    .map(CourseEnrollment
                            ::getProgressPercent)
                    .orElse(0);
        }

        return CourseResponse.builder()
                .id(c.getId())
                .courseId(c.getCourseId())
                .courseName(c.getCourseName())
                .courseCode(c.getCourseCode())
                .courseDescription(
                        c.getCourseDescription())
                .courseImage(c.getCourseImage())
                .coursePrice(c.getCoursePrice())
                .courseCategory(c.getCourseCategory())
                .courseDuration(c.getCourseDuration())
                .courseSchedule(c.getCourseSchedule())
                .courseStatus(c.getCourseStatus())
                .courseHighlights(
                        c.getCourseHighlights())
                .courseLearnContent(
                        c.getCourseLearnContent())
                .courseMedia(c.getCourseMedia())
                .instructor(c.getInstructor())
                .maxStudents(c.getMaxStudents())
                .enrolledCount((int) enrollRepo.countByCourseId(c.getId()))
                .createdAt(c.getCreatedAt())
                .isWishlisted(wishlisted)
                .isInCart(inCart)
                .isEnrolled(enrolled)
                .userProgressPercent(progress)
                .build();
    }

    private CourseEnrollmentResponse toEnrollmentResponse(CourseEnrollment e) {

        return CourseEnrollmentResponse.builder()
                .id(e.getId())
                .enrollmentId(e.getEnrollmentId())
                .userId(e.getUserId())
                .fullName(e.getFullName())
                .email(e.getEmail())
                .mobile(e.getMobile())
                .courseId(e.getCourse().getCourseId())
                .courseName(e.getCourse().getCourseName())
                .courseImage(e.getCourse().getCourseImage())
                .progressPercent(e.getProgressPercent())
                .status(e.getStatus())
                .certificateUrl(e.getCertificateUrl())
                .certificateIssuedAt(e.getCertificateIssuedAt())
                .completedAt(e.getCompletedAt())
                .enrolledAt(e.getEnrolledAt())
                .paymentId(e.getPaymentId())
                .paymentReference(e.getPaymentReference())
                .courseId(e.getCourse().getCourseId())
                .courseDbId(e.getCourse().getId())
                .courseName(e.getCourse().getCourseName())
                .paymentStatus(e.getPaymentStatus() != null ? e.getPaymentStatus().name() : null)
                .batchSlotId(e.getBatchSlot() != null ? e.getBatchSlot().getId() : null)
                .batchStartDate(e.getBatchSlot() != null ? e.getBatchSlot().getStartDate() : null)
                .slotOnHold(e.getBatchSlot() != null
                        && e.getSlotReservedAt() != null
                        && e.getPaymentStatus() != com.vayurathaEcom.vayuecom.enums.PaymentStatus.SUCCESS)
                .build();
    }

    private ApiResponseDto<?> success(int code, String msg, Object data) {
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(code)
                .message(msg)
                .data(data)
                .build();
    }

    private void setCourseSchedules(CoursesEntity course, List<CourseSchedule> schedules) {
        course.getCourseSchedule().clear();
        if (schedules == null) {
            return;
        }
        schedules.forEach(schedule -> schedule.setCourse(course));
        course.getCourseSchedule().addAll(schedules);
    }

    private ApiResponseDto<?> error(int code, String msg) {
        return ApiResponseDto.builder()
                .success(false)
                .statusCode(code)
                .message(msg)
                .build();
    }
}
