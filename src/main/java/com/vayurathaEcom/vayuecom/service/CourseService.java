package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.CoursesEntity;
import com.vayurathaEcom.vayuecom.enitity.CourseEnrollment;
import com.vayurathaEcom.vayuecom.enums.CourseStatus;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;

public interface CourseService {
    ApiResponseDto<?> createCourse(CourseRequestDTO dto, MultipartFile courseImage, List<MultipartFile> media);
    ApiResponseDto<?> updateCourse(Long id, CourseRequestDTO dto, MultipartFile courseImage, List<MultipartFile> media);
    ApiResponseDto<?> deleteCourse(Long id);
    ApiResponseDto<?> getAllCourses(Long userId);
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

    ApiResponseDto<?> getAvailableBatches(Long courseId);
    ApiResponseDto<?> selectBatch(String enrollmentId, Long batchSlotId);
    ApiResponseDto<?> createCoursePaymentOrder(String enrollmentId);
    ApiResponseDto<?> verifyCoursePayment(String enrollmentId, PaymentVerifyRequest request);
    void createStudentFromCourseEnrollment(CourseEnrollment enrollment);
}
