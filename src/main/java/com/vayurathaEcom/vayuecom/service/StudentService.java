package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.StudentRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.request.StudentSearchRequest;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.Student;
import org.springframework.web.multipart.MultipartFile;
import java.io.ByteArrayInputStream;

public interface StudentService {
    ApiResponseDto<?> createStudent(StudentRequestDTO dto);
    ApiResponseDto<?> updateStudent(Long id, StudentRequestDTO dto);
    ApiResponseDto<?> updateProgress(Long id, Integer progressPercent);
    ApiResponseDto<?> deleteStudent(Long id);
    ApiResponseDto<?> getAllStudents();
    ApiResponseDto<?> getStudentById(Long id);
    ImportResult<Student> importStudents(MultipartFile file);
    ByteArrayInputStream exportStudents(StudentSearchRequest request);
    ApiResponseDto<?> getStudentsFiltered(StudentSearchRequest request);
    ApiResponseDto<?> getArchivedStudents();
    ApiResponseDto<?> restoreStudent(Long id);
    ApiResponseDto<?> permanentlyDeleteStudent(Long id);
}