package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.*;
import com.vayurathaEcom.vayuecom.enitity.*;
import com.vayurathaEcom.vayuecom.enums.*;
import com.vayurathaEcom.vayuecom.repository.*;
import com.vayurathaEcom.vayuecom.service
        .CloudinaryService;
import com.vayurathaEcom.vayuecom.service.CourseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation
        .Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@Slf4j
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {
    private final CoursesRepository courseRepo;
    private final CourseEnrollmentRepository enrollRepo;
    private final WishlistRepository wishlistRepo;
    private final CartRepository cartRepo;
    private final CloudinaryService cloudinaryService;
    private final CloudinaryServiceImpl cloudinaryServiceImpl;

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

        long count = courseRepo.count() + 1;
        String courseId = String.format("CRS%03d", count);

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
    public ApiResponseDto<?> getAllCourses(
            Long userId) {

        List<CoursesEntity> courses =
                courseRepo.findAll();

        if (courses.isEmpty()) {
            return error(404, "No courses found");
        }

        List<CourseResponse> response =
                courses.stream()
                        .map(c -> toCourseResponse(
                                c, userId))
                        .toList();

        return success(200,
                "Courses fetched: " + courses.size(),
                response);
    }

    @Override
    public ApiResponseDto<?> getCourseById(
            Long id, Long userId) {

        CoursesEntity course =
                courseRepo.findById(id).orElse(null);

        if (course == null) {
            return error(404,
                    "Course not found with ID: " + id);
        }

        return success(200, "Course found",
                toCourseResponse(course, userId));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> enroll(
            CourseEnrollmentRequestDTO dto) {

        CoursesEntity course =
                courseRepo.findById(dto.getCourseId())
                        .orElse(null);

        if (course == null) {
            return error(404, "Course not found");
        }

        if (enrollRepo.existsByUserIdAndCourseId(
                dto.getUserId(), dto.getCourseId())) {
            return error(409,
                    "Already enrolled in '" +
                            course.getCourseName() + "'");
        }

        if (course.getEnrolledCount() >=
                course.getMaxStudents()) {
            return error(400,
                    "Course is full! Max: " +
                            course.getMaxStudents());
        }

        long count = enrollRepo.count() + 1;
        String enrollmentId = String.format(
                "CE%04d", count);

        CourseEnrollment enrollment =
                CourseEnrollment.builder()
                        .enrollmentId(enrollmentId)
                        .userId(dto.getUserId())
                        .fullName(dto.getFullName())
                        .email(dto.getEmail())
                        .mobile(dto.getMobile())
                        .course(course)
                        .progressPercent(0)
                        .status(EnrollmentStatus.PENDING)
                        .build();

        enrollRepo.save(enrollment);
        courseRepo.incrementEnrolledCount(
                course.getId());

        log.info("Enrolled: {} → {}",
                enrollmentId, course.getCourseId());

        return success(201,
                "Enrolled in '" +
                        course.getCourseName() +
                        "' successfully",
                toEnrollmentResponse(enrollment));
    }

    @Override
    public ApiResponseDto<?> getEnrollmentById(
            Long id) {
        return enrollRepo.findById(id)
                .<ApiResponseDto<?>>map(e -> success(
                        200, "Enrollment found", toEnrollmentResponse(e)))
                .orElseGet(() -> error(404, "Enrollment not found"));
    }

    @Override
    public ApiResponseDto<?> getAllEnrollments() {

        List<CourseEnrollment> list =
                enrollRepo.findAll();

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
    public ApiResponseDto<?> getUserEnrollments(
            Long userId) {

        List<CourseEnrollment> list =
                enrollRepo.findByUserId(userId);

        if (list.isEmpty()) {
            return success(200,
                    "No enrollments found",
                    List.of());
        }

        return success(200,
                "User enrollments: " + list.size(),
                list.stream()
                        .map(this::toEnrollmentResponse)
                        .toList());
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateProgress(
            Long userId,
            Long courseId,
            UpdateProgressRequest request) {

        CourseEnrollment enrollment =
                enrollRepo.findByUserIdAndCourseId(
                        userId, courseId).orElse(null);

        if (enrollment == null) {
            return error(404,
                    "Enrollment not found");
        }

        int oldProgress =
                enrollment.getProgressPercent();
        enrollment.setProgressPercent(
                request.getProgressPercent());

        // 100% → Auto complete + Certificate
        if (request.getProgressPercent() == 100
                && oldProgress < 100) {

            enrollment.setStatus(
                    EnrollmentStatus.ENROLLED);
            enrollment.setCompletedAt(
                    LocalDateTime.now());

            String certUrl =
                    generateCertificate(enrollment);
            enrollment.setCertificateUrl(certUrl);
            enrollment.setCertificateIssuedAt(
                    LocalDateTime.now());

            log.info("Certificate issued: {}",
                    enrollment.getEnrollmentId());
        }

        enrollRepo.save(enrollment);

        return success(200,
                "Progress updated to " +
                        request.getProgressPercent() + "%",
                toEnrollmentResponse(enrollment));
    }

    @Override
    public ApiResponseDto<?> getUserCertificates(
            Long userId) {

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
    public ApiResponseDto<?> getUserCourseSummary(
            Long userId) {

        List<CourseEnrollment> enrollments =
                enrollRepo.findByUserId(userId);

        List<CourseEnrollment> certs =
                enrollRepo
                        .findByUserIdAndCertificateUrlIsNotNull(
                                userId);

        long wishlistCount =
                wishlistRepo.countByUserId(userId);

        long cartCount =
                cartRepo.countByUserId(userId);

        Map<String, Object> summary =
                new HashMap<>();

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

    private String generateCertificate(
            CourseEnrollment e) {
        return String.format(
                "https://vayuratha.com/certificates" +
                        "/%s_%s.pdf",
                e.getEnrollmentId(),
                e.getCourse().getCourseCode());
    }

    public CourseResponse toCourseResponse(
            CoursesEntity c, Long userId) {

        boolean wishlisted = userId != null &&
                wishlistRepo
                        .existsByUserIdAndServiceEntity_Id(
                                userId, c.getId());

        boolean inCart = userId != null &&
                cartRepo.existsByUserIdAndServiceId(
                        userId, c.getId());

        boolean enrolled = userId != null &&
                enrollRepo.existsByUserIdAndCourseId(
                        userId, c.getId());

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
                .enrolledCount(c.getEnrolledCount())
                .createdAt(c.getCreatedAt())
                .isWishlisted(wishlisted)
                .isInCart(inCart)
                .isEnrolled(enrolled)
                .userProgressPercent(progress)
                .build();
    }

    public CourseEnrollmentResponse  toEnrollmentResponse(
            CourseEnrollment e) {

        return CourseEnrollmentResponse.builder()
                .id(e.getId())
                .enrollmentId(e.getEnrollmentId())
                .userId(e.getUserId())
                .fullName(e.getFullName())
                .email(e.getEmail())
                .mobile(e.getMobile())
                .courseId(e.getCourse().getCourseId())
                .courseName(
                        e.getCourse().getCourseName())
                .courseImage(
                        e.getCourse().getCourseImage())
                .progressPercent(e.getProgressPercent())
                .status(e.getStatus())
                .certificateUrl(e.getCertificateUrl())
                .certificateIssuedAt(
                        e.getCertificateIssuedAt())
                .completedAt(e.getCompletedAt())
                .enrolledAt(e.getEnrolledAt())
                .build();
    }

    private ApiResponseDto<?> success(
            int code, String msg, Object data) {
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(code)
                .message(msg)
                .data(data)
                .build();
    }

    private void setCourseSchedules(
            CoursesEntity course, List<CourseSchedule> schedules) {
        course.getCourseSchedule().clear();

        if (schedules == null) {
            return;
        }

        schedules.forEach(schedule -> schedule.setCourse(course));
        course.getCourseSchedule().addAll(schedules);
    }

    private ApiResponseDto<?> error(
            int code, String msg) {
        return ApiResponseDto.builder()
                .success(false)
                .statusCode(code)
                .message(msg)
                .build();
    }
}
