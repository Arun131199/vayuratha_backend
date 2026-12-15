package com.vayurathaEcom.vayuecom.service.course;

import com.vayurathaEcom.vayuecom.DTO.request.CourseCategoryRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CourseCategoryService {
    ApiResponseDto<?> createCategory(CourseCategoryRequestDTO dto, MultipartFile icon);
    ApiResponseDto<?> updateCategory(Long id, CourseCategoryRequestDTO dto, MultipartFile icon);
    ApiResponseDto<?> deleteCategory(Long id);
    ApiResponseDto<?> reorderCategories(List<Long> categoryIds);
    ApiResponseDto<?> getAllCategories(boolean includeCourses, Long userId);
    ApiResponseDto<?> getCategoryById(Long id, Long userId);
    ApiResponseDto<?> getCoursesByCategory(Long categoryId, Long userId);
}
