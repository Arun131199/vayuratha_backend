package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.*;
import com.vayurathaEcom.vayuecom.enitity.*;
import com.vayurathaEcom.vayuecom.enitity.course.CourseCategory;
import com.vayurathaEcom.vayuecom.enitity.course.CourseEnrollment;
import com.vayurathaEcom.vayuecom.enitity.course.CourseSchedule;
import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.enums.*;
import com.vayurathaEcom.vayuecom.repository.*;
import com.vayurathaEcom.vayuecom.repository.course.CourseBatchSlotRepository;
import com.vayurathaEcom.vayuecom.repository.course.CourseCategoryRepository;
import com.vayurathaEcom.vayuecom.repository.course.CourseEnrollmentRepository;
import com.vayurathaEcom.vayuecom.repository.course.CoursesRepository;
import com.vayurathaEcom.vayuecom.service.CertificateGeneratorService;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.service.course.CourseService;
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
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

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
    private final CourseCategoryRepository categoryRepo;
    private final CourseBatchSlotRepository batchSlotRepo;
    private final com.vayurathaEcom.vayuecom.service.RpcFileService rpcFiles;

    private static final String DEFAULT_PLACEHOLDER_IMAGE = "https://via.placeholder.com/400x300.png?text=No+Image";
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

        if (dto.getCategoryId() != null && categoryRepo.findById(dto.getCategoryId()).isEmpty()) {
            return error(404, "Course category not found");
        }

        CourseCategory category = resolveCourseCategory(dto.getCategoryId(), dto.getCourseCategory());
        String resolvedCategoryName = category != null ? category.getName() : dto.getCourseCategory();

        List<CoursesEntity> combo = comboCourses(dto.getComboCourseIds(), null);

        String imageUrl = null;
        if (courseImage != null && !courseImage.isEmpty()) {
            imageUrl = cloudinaryService.uploadFile(courseImage, FOLDER);
        } else if (combo != null) {
            imageUrl = combo.getFirst().getCourseImage();
        }

        List<String> mediaUrls = (media != null && !media.isEmpty())
                ? cloudinaryService.uploadFiles(media, FOLDER)
                : List.of();

        String courseId = generateCourseId();

        int nextOrder = courseRepo.findAll().stream()
                .map(CoursesEntity::getDisplayOrder)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1;

        CoursesEntity entity = CoursesEntity.builder()
                .courseId(courseId)
                .courseName(dto.getCourseName())
                .courseCode(dto.getCourseCode())
                .courseDescription(dto.getCourseDescription())
                .courseImage(imageUrl)
                .coursePrice(dto.getCoursePrice())
                .category(category)
                .courseCategory(resolvedCategoryName)
                .courseDuration(dto.getCourseDuration())
                .courseHighlights(dto.getCourseHighlights())
                .courseLearnContent(dto.getCourseLearnContent())
                .courseMedia(mediaUrls)
                .comboFirstId(combo == null ? null : combo.get(0).getId())
                .comboSecondId(combo == null ? null : combo.get(1).getId())
                .tag(label(dto.getTag(), null))
                .initialAmount(dto.getInitialAmount())
                .candidatesText(label(dto.getCandidatesText(), null))
                .instructor(dto.getInstructor())
                .maxStudents(dto.getMaxStudents() != null ? dto.getMaxStudents() : 30)
                .courseStatus(CourseStatus.ACTIVE)
                .displayOrder(nextOrder)
                .build();

        setCourseSchedules(entity, dto.getCourseSchedule());
        checkInitialAmount(entity);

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

        if (dto.getCategoryId() != null && categoryRepo.findById(dto.getCategoryId()).isEmpty()) {
            return error(404, "Course category not found");
        }

        // Left out: stays what it was. A course never turns into a combo, or back
        if (course.combo() && dto.getComboCourseIds() != null) {
            List<CoursesEntity> combo = comboCourses(dto.getComboCourseIds(), course.getId());
            if (combo == null) return error(400, "Choose two courses for the combo");
            course.setComboFirstId(combo.get(0).getId());
            course.setComboSecondId(combo.get(1).getId());
        }

        if (newImage != null && !newImage.isEmpty()) {
            if (ownImage(course)) {
                cloudinaryService.deleteFile(cloudinaryServiceImpl.extractPublicId(course.getCourseImage()));
            }
            course.setCourseImage(cloudinaryService.uploadFile(newImage, FOLDER));
        }

        if (newMedia != null && !newMedia.isEmpty()) {
            if (course.getCourseMedia() != null && !course.getCourseMedia().isEmpty()) {
                List<String> oldIds = course.getCourseMedia().stream()
                        .map(cloudinaryServiceImpl::extractPublicId)
                        .filter(Objects::nonNull)
                        .toList();
                cloudinaryService.deleteFiles(oldIds);
            }
            course.setCourseMedia(cloudinaryService.uploadFiles(newMedia, FOLDER));
        }

        CourseCategory category = resolveCourseCategory(dto.getCategoryId(), dto.getCourseCategory());
        String resolvedCategoryName = category != null ? category.getName() : dto.getCourseCategory();

        course.setCourseName(dto.getCourseName());
        course.setCourseCode(dto.getCourseCode());
        course.setCourseDescription(dto.getCourseDescription());
        course.setCoursePrice(dto.getCoursePrice());
        course.setCategory(category);
        course.setCourseCategory(resolvedCategoryName);
        course.setCourseDuration(dto.getCourseDuration());
        setCourseSchedules(course, dto.getCourseSchedule());
        course.setCourseHighlights(dto.getCourseHighlights());
        course.setCourseLearnContent(dto.getCourseLearnContent());
        course.setTag(label(dto.getTag(), course.getTag()));
        if (dto.getInitialAmount() != null) course.setInitialAmount(dto.getInitialAmount());
        checkInitialAmount(course);
        course.setCandidatesText(label(dto.getCandidatesText(), course.getCandidatesText()));
        course.setInstructor(dto.getInstructor());
        if (dto.getMaxStudents() != null) {
            course.setMaxStudents(dto.getMaxStudents());
        }

        CoursesEntity updated = courseRepo.save(course);
        log.info("Course updated: {}", updated.getCourseId());

        return success(200, "Course updated successfully", toCourseResponse(updated, null));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteCourse(Long id) {
        CoursesEntity course = courseRepo.findById(id).orElse(null);

        if (course == null) {
            return error(404, "Course not found");
        }

        List<CoursesEntity> usedIn = courseRepo.findByComboFirstIdOrComboSecondId(id, id);
        if (!usedIn.isEmpty()) {
            return error(409, "This course is in the combo '" + usedIn.getFirst().getCourseName() + "'. Delete the combo first");
        }

        if (ownImage(course)) {
            cloudinaryService.deleteFile(
                    cloudinaryServiceImpl.extractPublicId(course.getCourseImage()));
        }
        if (course.getCourseMedia() != null) {
            cloudinaryService.deleteFiles(
                    course.getCourseMedia().stream()
                            .map(cloudinaryServiceImpl::extractPublicId)
                            .filter(Objects::nonNull)
                            .toList());
        }

        batchSlotRepo.deleteAll(batchSlotRepo.findByCourse_IdOrderByStartDateAsc(course.getId()));
        courseRepo.delete(course);

        log.info("Course deleted: {}", course.getCourseId());

        return success(200,
                "Course '" + course.getCourseName() + "' deleted successfully", null);
    }

    @Override
    public ApiResponseDto<?> getAllCourses(Long userId, boolean combos) {
        List<CoursesEntity> courses = courseRepo.findAll().stream()
                .filter(c -> c.getCourseStatus() == CourseStatus.ACTIVE && (combos || !c.combo()))
                .sorted(Comparator.comparing(
                                CoursesEntity::getDisplayOrder,
                                Comparator.nullsLast(Comparator.naturalOrder())
                        ).thenComparing(CoursesEntity::getId)
                )
                .toList();

        if (courses.isEmpty()) {
            return error(404, "No courses found");
        }

        List<CourseResponse> response = courses.stream()
                .map(c -> toCourseResponse(c, userId))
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
        if (course.combo()) {
            return error(400, "Please update the app to book this combo");
        }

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

            existing.setFullName(dto.getFullName());
            existing.setEmail(dto.getEmail());
            existing.setMobile(dto.getMobile());
            existing.setBundleWith(null); // chosen on its own now; an add-on sets it again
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

        CourseEnrollment enrollment = CourseEnrollment.builder()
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

        log.info("Enrollment started: {} → {}", enrollmentId, course.getCourseId());

        return success(201,
                "Enrollment created for '" + course.getCourseName() + "'. Select a batch to continue.",
                toEnrollmentResponse(enrollment));
    }

    /** The two courses of a combo, or null when no combo is asked for. */
    private List<CoursesEntity> comboCourses(List<Long> ids, Long comboId) {
        if (ids == null || ids.isEmpty()) return null;
        List<CoursesEntity> found = ids.stream().distinct().filter(id -> id != null && !id.equals(comboId))
                .map(id -> courseRepo.findById(id).orElse(null)).filter(Objects::nonNull).toList();
        String problem = ids.size() != 2 || found.size() != 2 ? "Choose two different courses for the combo"
                : found.stream().anyMatch(CoursesEntity::combo) ? "A combo can't be part of another combo"
                : found.stream().allMatch(CoursesEntity::rpc) ? "A combo can have only one RPC course"
                : found.stream().anyMatch(c -> c.getCoursePrice().signum() <= 0) ? "Both courses need a price" : null;
        if (problem != null) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, problem);
        }
        return found;
    }

    /** A combo starts with the picture of its first course: that file must stay while another course shows it. */
    private boolean ownImage(CoursesEntity course) {
        return course.getCourseImage() != null && courseRepo.countByCourseImage(course.getCourseImage()) <= 1;
    }

    private CourseResponse.Combo comboView(CoursesEntity c, Long userId) {
        if (!c.combo()) return null;
        List<CoursesEntity> two = java.util.stream.Stream.of(c.getComboFirstId(), c.getComboSecondId())
                .map(id -> courseRepo.findById(id).orElse(null)).filter(Objects::nonNull).toList();
        return new CourseResponse.Combo(two.size() == 2 && two.stream().allMatch(x -> x.getCourseStatus() == CourseStatus.ACTIVE),
                two.stream().map(CoursesEntity::getCoursePrice).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add),
                two.stream().map(x -> new CourseResponse.ComboCourse(x.getId(), x.getCourseName(), x.getCourseImage(), x.getCoursePrice(),
                        x.getCourseDuration(), x.rpc(), userId != null && enrollRepo.findByUserIdAndCourseId(userId, x.getId())
                        .filter(e -> e.getPaymentStatus() == com.vayurathaEcom.vayuecom.enums.PaymentStatus.SUCCESS).isPresent())).toList());
    }

    private static void checkInitialAmount(CoursesEntity c) {
        if (c.getInitialAmount() == null || c.getInitialAmount().signum() == 0) {
            c.setInitialAmount(null);
            return;
        }
        String problem = c.getInitialAmount().compareTo(java.math.BigDecimal.ONE) < 0 || c.getInitialAmount().compareTo(c.getCoursePrice()) >= 0
                ? "The initial amount must be less than the course price" : null;
        if (problem != null) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, problem);
        }
    }

    private static String label(String value, String current) {
        if (value == null) return current;
        String v = value.trim();
        if (v.length() > 30) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Course tag and candidates text can have 30 letters at most");
        }
        return v.isEmpty() ? null : v;
    }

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
                .sorted(Comparator.comparing(CourseEnrollment::getId))
                .toList();

        if (list.isEmpty()) {
            return error(404, "No enrollments found");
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
                .sorted(Comparator.comparing(CourseEnrollment::getId))
                .map(this::toEnrollmentResponse)
                .toList();

        return success(200, "Archived enrollments: " + enrollments.size(), enrollments);
    }

    @Override
    public ApiResponseDto<?> getUserEnrollments(Long userId) {
        List<CourseEnrollment> list = enrollRepo.findByUserId(userId).stream().filter(e -> !e.unpaidAddOn()).toList();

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
                "Progress updated to " + request.getProgressPercent() + "%",
                toEnrollmentResponse(enrollment));
    }

    @Override
    public ApiResponseDto<?> getUserCertificates(Long userId) {
        List<CertificateResponse> certs = certificates(userId);
        if (certs.isEmpty()) {
            return success(200, "No certificates yet", List.of());
        }
        return success(200, "Certificates: " + certs.size(), certs);
    }

    /** RPC certificates staff added, then the course certificates. */
    private List<CertificateResponse> certificates(Long userId) {
        return java.util.stream.Stream.concat(
                rpcFiles.certificatesOf(userId).stream(),
                enrollRepo.findByUserIdAndCertificateUrlIsNotNull(userId).stream().map(e -> CertificateResponse.builder()
                        .enrollmentId(e.getEnrollmentId())
                        .studentName(e.getFullName())
                        .courseName(e.getCourse().getCourseName())
                        .courseCode(e.getCourse().getCourseCode())
                        .certificateUrl(e.getCertificateUrl())
                        .completedAt(e.getCompletedAt())
                        .issuedAt(e.getCertificateIssuedAt())
                        .build())).toList();
    }

    @Override
    public ApiResponseDto<?> getUserCourseSummary(Long userId) {
        List<CourseEnrollment> enrollments = enrollRepo.findByUserId(userId).stream().filter(e -> !e.unpaidAddOn()).toList();
        List<CourseEnrollment> certs = enrollRepo.findByUserIdAndCertificateUrlIsNotNull(userId);
        long wishlistCount = wishlistRepo.countByUserId(userId);
        long cartCount = cartRepo.countByUserId(userId);

        Map<String, Object> summary = new HashMap<>();
        summary.put("userId", userId);
        summary.put("enrolledCourses", enrollments.stream().map(this::toEnrollmentResponse).toList());
        summary.put("enrolledCount", enrollments.size());
        summary.put("completedCount", certs.size());
        summary.put("certificates", certificates(userId));
        summary.put("wishlistCount", wishlistCount);
        summary.put("cartCount", cartCount);

        return success(200, "Summary fetched", summary);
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
                        getCellStr(row, 0),
                        getCellStr(row, 1),
                        getCellStr(row, 2),
                        getCellStr(row, 3),
                        getCellStr(row, 4),
                        getCellStr(row, 5),
                        getCellStr(row, 6),
                        getCellStr(row, 7)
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
            Set<String> usedIds = new HashSet<>();
            List<CoursesEntity> toSave = result.getSuccessItems().stream()
                    .map(entity -> {
                        String newId = generateCourseId(usedIds);
                        usedIds.add(newId);
                        entity.setCourseId(newId);

                        CourseCategory cat = resolveCourseCategory(null, entity.getCourseCategory());
                        entity.setCategory(cat);
                        if (cat != null) {
                            entity.setCourseCategory(cat.getName());
                        }
                        return entity;
                    })
                    .toList();
            courseRepo.saveAll(toSave);
            log.info("Imported {} courses", result.getSuccessCount());
        }

        return result;
    }

    @Override
    @Transactional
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
        com.vayurathaEcom.vayuecom.util.StatusRules.check(com.vayurathaEcom.vayuecom.util.StatusRules.ENROLLMENT, oldStatus, status);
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
                                    Map.of(
                                            "type", "COURSE_STATUS",
                                            "target", "MyCourses",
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
    @Transactional
    public ApiResponseDto<?> reorderCourses(CourseReorderRequest request) {
        List<Long> courseIds = request.getCourseIds();
        if (courseIds == null || courseIds.isEmpty()) {
            return error(400, "Course IDs are required");
        }

        if (new HashSet<>(courseIds).size() != courseIds.size()) {
            return error(400, "Duplicate course IDs are not allowed");
        }

        List<CoursesEntity> courses = courseRepo.findAllById(courseIds);
        if (courses.size() != courseIds.size()) {
            return error(404, "One or more courses not found");
        }

        Map<Long, CoursesEntity> courseMap = courses.stream().collect(Collectors.toMap(
                CoursesEntity::getId,
                course -> course
        ));

        for (int i = 0; i < courseIds.size(); i++) {
            CoursesEntity course = courseMap.get(courseIds.get(i));
            course.setDisplayOrder(i + 1);
        }

        courseRepo.saveAll(courses);
        return success(200, "Courses reordered successfully", courseIds);
    }

    @Override
    public ByteArrayInputStream exportEnrollments(com.vayurathaEcom.vayuecom.enums.ExportType exportType) {
        if (exportType == null) {
            throw new RuntimeException("ExportType is required (EXCEL,CSV,PDF)");
        }
        Set<Long> archivedIds = new HashSet<>(archivedRecordRepository.findByLeadType(LeadType.COURSE)
                .stream()
                .map(ArchivedRecord::getEntityId)
                .toList());
        List<CourseEnrollment> data = enrollRepo.findAll().stream()
                .filter(enrollment -> !archivedIds.contains(enrollment.getId()))
                .sorted(Comparator.comparing(CourseEnrollment::getId))
                .toList();
        return fileService.export(
                data,
                exportType,
                "Vayuratha Private Limited",
                "Course Enrollments Report",
                CourseEnrollment.class);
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
        return Arrays.stream(value.split("\\|"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String getCellStr(Row row, int col) {
        Cell cell = row.getCell(col, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null) return "";

        return com.vayurathaEcom.vayuecom.component.imports.GenericImporter.cellToString(cell);
    }

    private String generateCourseId() {
        return generateCourseId(Set.of());
    }

    private String generateCourseId(Set<String> excludeIds) {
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
                    .filter(c -> c.getCourseStatus() != CourseStatus.ARCHIVED)
                    .sorted(Comparator.comparing(CoursesEntity::getId))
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
        boolean wishlisted = userId != null
                && wishlistRepo.existsByUserIdAndItemTypeAndItemId(
                userId, WishlistItemType.COURSES, c.getId());
        boolean inCart = userId != null
                && cartRepo.existsByUserIdAndItemTypeAndItemId(
                userId, CartItemType.COURSES, c.getId());
        CourseEnrollment mine = userId == null ? null
                : enrollRepo.findByUserIdAndCourseId(userId, c.getId()).filter(e -> !e.unpaidAddOn()).orElse(null);
        boolean enrolled = mine != null;
        Integer progress = enrolled ? mine.getProgressPercent() : null;

        Long resolvedCategoryId = c.getCategory() != null ? c.getCategory().getId() : null;
        String resolvedCategoryName = c.getCategory() != null ? c.getCategory().getName() : c.getCourseCategory();

        return CourseResponse.builder()
                .id(c.getId())
                .courseId(c.getCourseId())
                .courseName(c.getCourseName())
                .courseCode(c.getCourseCode())
                .courseDescription(c.getCourseDescription())
                .courseImage(c.getCourseImage())
                .coursePrice(c.getCoursePrice())
                .categoryId(resolvedCategoryId)
                .courseCategory(resolvedCategoryName)
                .courseDuration(c.getCourseDuration())
                .courseSchedule(c.getCourseSchedule())
                .courseStatus(c.getCourseStatus())
                .courseHighlights(c.getCourseHighlights())
                .courseLearnContent(c.getCourseLearnContent())
                .courseMedia(c.getCourseMedia())
                .rpc(c.rpc())
                .combo(comboView(c, userId))
                .tag(c.getTag())
                .initialAmount(c.getInitialAmount())
                .candidatesText(c.getCandidatesText())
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
                .courseDbId(e.getCourse().getId())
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
                .paymentStatus(e.getPaymentStatus() != null ? e.getPaymentStatus().name() : null)
                .comboName(e.getComboName())
                .totalFee(e.getTotalFee())
                .amountPaid(e.getAmountPaid())
                .balance(e.balance())
                .bookedWith(e.getPaymentStatus() != com.vayurathaEcom.vayuecom.enums.PaymentStatus.SUCCESS ? null
                        : e.getBundleWith() != null ? e.getBundleWith() : e.getAddOnEnrollmentId())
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

    private CourseCategory resolveCourseCategory(Long categoryId, String categoryName) {
        if (categoryId != null) {
            return categoryRepo.findById(categoryId).orElse(null);
        }
        if (categoryName != null && !categoryName.isBlank()) {
            String trimmed = categoryName.trim();
            return categoryRepo.findByNameIgnoreCase(trimmed)
                    .orElseGet(() -> categoryRepo.save(
                            CourseCategory.builder()
                                    .name(trimmed)
                                    .active(true)
                                    .build()
                    ));
        }
        return null;
    }
}