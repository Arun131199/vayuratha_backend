package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.CourseCategoryRequestDTO;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.CourseCategoryResponse;
import com.vayurathaEcom.vayuecom.DTO.response.CourseResponse;
import com.vayurathaEcom.vayuecom.enitity.course.CourseCategory;
import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.enums.CourseStatus;
import com.vayurathaEcom.vayuecom.repository.course.CourseCategoryRepository;
import com.vayurathaEcom.vayuecom.repository.course.CoursesRepository;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.service.course.CourseCategoryService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class CourseCategoryServiceImpl implements CourseCategoryService {
    private final CourseCategoryRepository categoryRepo;
    private final CoursesRepository coursesRepo;
    private final CourseServiceImpl courseServiceImpl;
    private final CloudinaryService cloudinaryService;
    private final CloudinaryServiceImpl cloudinaryServiceImpl;

    private static final String FOLDER="course-category";


    @Override
    @Transactional
    public ApiResponseDto<?> createCategory(CourseCategoryRequestDTO dto, MultipartFile icon) {
        if(categoryRepo.existsByNameIgnoreCase(dto.getName().trim())){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(409)
                    .message("Course category already exists")
                    .build();
        }

        String iconUrl= dto.getIconUrl();
        if(icon!=null&&!icon.isEmpty()){
            iconUrl=cloudinaryService.uploadFile(icon,FOLDER);
        }

        int nextOrder=dto.getDisplayOrder()!=null
                ?dto.getDisplayOrder()
                :categoryRepo.findAll().stream()
                 .map(CourseCategory::getDisplayOrder)
                 .filter(Objects::nonNull)
                 .max(Integer::compareTo)
                 .orElse(0) + 1;

        CourseCategory saved=categoryRepo.save(CourseCategory.builder()
                .name(dto.getName().trim())
                .description(dto.getDescription())
                .iconUrl(iconUrl)
                .displayOrder(nextOrder)
                .active(dto.getActive()!=null?dto.getActive():true)
                .build()
        );

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("Course Category created Successfully")
                .data(toResponse(saved,false,null)).build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateCategory(Long id, CourseCategoryRequestDTO dto, MultipartFile icon) {
        CourseCategory cat=categoryRepo.findById(id).orElse(null);
        if(cat==null){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Course category not found")
                    .build();
        }

        if(icon!=null&&!icon.isEmpty()){
            if(cloudinaryServiceImpl.extractPublicId(cat.getIconUrl())!=null){
                cloudinaryService.deleteFile(cloudinaryServiceImpl.extractPublicId(cat.getIconUrl()));
            }
            cat.setIconUrl(cloudinaryService.uploadFile(icon,FOLDER));
        } else if (dto.getIconUrl()!=null) {
            cat.setIconUrl(dto.getIconUrl());
        }

        cat.setName(dto.getName().trim());
        cat.setDescription(dto.getDescription());
        if(dto.getDisplayOrder()!=null){
            cat.setDisplayOrder(dto.getDisplayOrder());
        }
        if(dto.getActive()!=null){
            cat.setActive(dto.getActive());
        }

        CourseCategory updated=categoryRepo.save(cat);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Course category updated")
                .data(toResponse(updated, false, null))
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteCategory(Long id) {
        CourseCategory cat=categoryRepo.findById(id).orElse(null);
        if(cat==null){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Course category was not found")
                    .build();
        }
        long linkedCount=coursesRepo.countByCategory_IdAndCourseStatus(id, CourseStatus.ACTIVE);
        if(linkedCount>0){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(409)
                    .message("Cannot delete category with"+linkedCount+"active course")
                    .build();
        }
        if(cat.getIconUrl()!=null){
            cloudinaryService.deleteFile(cloudinaryServiceImpl.extractPublicId(cat.getIconUrl()));
        }
        categoryRepo.delete(cat);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Course Category Deleted Successfully")
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> reorderCategories(List<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return ApiResponseDto.builder().success(false).statusCode(400)
                    .message("Category IDs are required").build();
        }
        if (new HashSet<>(categoryIds).size() != categoryIds.size()) {
            return ApiResponseDto.builder().success(false).statusCode(400)
                    .message("Duplicate category IDs are not allowed").build();
        }
        List<CourseCategory> categories = categoryRepo.findAllById(categoryIds);
        if (categories.size() != categoryIds.size()) {
            return ApiResponseDto.builder().success(false).statusCode(404)
                    .message("One or more course categories not found").build();
        }
        categories.forEach(cat -> cat.setDisplayOrder(categoryIds.indexOf(cat.getId()) + 1));
        categoryRepo.saveAll(categories);
        return ApiResponseDto.builder().success(true).statusCode(200)
                .message("Course categories reordered successfully")
                .data(categoryIds).build();
    }

    @Override
    public ApiResponseDto<?> getAllCategories(boolean includeCourses, Long userId) {
        List<CourseCategoryResponse> list = categoryRepo.findAll().stream()
                .sorted(Comparator.comparing(CourseCategory::getDisplayOrder, Comparator.nullsLast
                                (Comparator.naturalOrder()))
                        .thenComparing(CourseCategory::getId))
                .map(cat -> toResponse(cat, includeCourses, userId))
                .toList();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Categories fetched: " + list.size())
                .data(list).build();
    }

    @Override
    public ApiResponseDto<?> getCategoryById(Long id, Long userId) {
        CourseCategory cat=categoryRepo.findById(id).orElse(null);
        if(cat==null){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Course category was not found")
                    .build();
        }
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Category found by id")
                .data(toResponse(cat,true,userId))
                .build();
    }

    @Override
    public ApiResponseDto<?> getCoursesByCategory(Long categoryId, Long userId) {
        CourseCategory category=categoryRepo.findById(categoryId).orElse(null);
        if(category==null){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Course category not found")
                    .build();
        }

        List<CourseResponse> courses=coursesRepo
                .findByCategory_IdAndCourseStatusOrderByDisplayOrderAscIdAsc(categoryId,CourseStatus.ACTIVE)
                .stream()
                .map(c->courseServiceImpl.toCourseResponse(c,userId))
                .toList();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Course in"+category.getId()+" : "+courses.size())
                .data(courses)
                .build();
    }

    private CourseCategoryResponse toResponse(CourseCategory cat,boolean includeCourses,Long userId){
        List<CoursesEntity> activeCourse=coursesRepo
                .findByCategory_IdAndCourseStatusOrderByDisplayOrderAscIdAsc(cat.getId(), CourseStatus.ACTIVE);

        return CourseCategoryResponse.builder()
                .id(cat.getId())
                .name(cat.getName())
                .description(cat.getDescription())
                .iconUrl(cat.getIconUrl())
                .displayOrder(cat.getDisplayOrder())
                .active(cat.getActive())
                .courseCount((long) activeCourse.size())
                .courses(includeCourses
                        ? activeCourse.stream().map(c -> courseServiceImpl.toCourseResponse(c, userId)).toList()
                        : null)
                .createdAt(cat.getCreatedAt())
                .build();
    }

}
