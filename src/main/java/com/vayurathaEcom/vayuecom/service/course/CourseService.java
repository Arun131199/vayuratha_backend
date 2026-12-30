package com.vayurathaEcom.vayuecom.service.course;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.enitity.course.CourseEnrollment;
import com.vayurathaEcom.vayuecom.enums.CourseStatus;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;

public interface CourseService {
    ApiResponseDto<?> createCourse(CourseRequestDTO dto, MultipartFile courseImage, List<MultipartFile> media);
    ApiResponseDto<?> updateCourse(Long id, CourseRequestDTO dto, MultipartFile courseImage, List<MultipartFile> media);
    ApiResponseDto<?> deleteCourse(Long id);
    ApiResponseDto<?> getAllCourses(Long userId, boolean combos);
    ApiResponseDto<?> getCourseById(Long id, Long userId);
    ApiResponseDto<?> enroll(CourseEnrollmentRequestDTO dto);

    ApiResponseDto<?> getEnrollmentById(Long id);
    ApiResponseDto<?> getAllEnrollments();
    ApiResponseDto<?> getArchivedEnrollments();
    ApiResponseDto<?> getUserEnrollments(Long userId);
    ApiResponseDto<?> updateProgress(Long userId,Long courseId, UpdateProgressRequest request);
    ApiResponseDto<?> getUserCertificates(Long userId);
    ApiResponseDto<?> getUserCourseSummary(Long userId);

    ApiResponseDto<?> getCourseStats();
    ImportResult<CoursesEntity> importCourses(MultipartFile file);
    ByteArrayInputStream exportCourses(CourseSearchRequest request);

    ApiResponseDto<?> updateCourseStatus(Long id, CourseStatus status);
    ApiResponseDto<?> archiveCourse(Long id);
    ApiResponseDto<?> restoreCourse(Long id);
    ApiResponseDto<?> getArchivedCourses();
    ApiResponseDto<?> updateEnrollmentStatus(Long id, com.vayurathaEcom.vayuecom.enums.EnrollmentStatus status, String remarks);
    ByteArrayInputStream exportEnrollments(com.vayurathaEcom.vayuecom.enums.ExportType exportType);

    void createStudentFromCourseEnrollment(CourseEnrollment enrollment);

    ApiResponseDto<?> reorderCourses(CourseReorderRequest request);
}