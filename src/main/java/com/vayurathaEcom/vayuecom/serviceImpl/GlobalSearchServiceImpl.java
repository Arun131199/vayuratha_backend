package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.GlobalSearchResult;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.repository.course.CoursesRepository;
import com.vayurathaEcom.vayuecom.service.GlobalSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GlobalSearchServiceImpl implements GlobalSearchService {

    private final ProductRepository productRepo;
    private final ServiceRepository serviceRepo;
    private final CoursesRepository courseRepo;

    @Override
    public ApiResponseDto<?> search(String query) {
        List<GlobalSearchResult> results = new ArrayList<>();

        if (query == null || query.isBlank()) {
            return ApiResponseDto.builder()
                    .success(true)
                    .statusCode(200)
                    .message("No query provided")
                    .data(results)
                    .build();
        }

        productRepo.searchByNameOrCategory(query)
                .forEach(p -> results.add(GlobalSearchResult.builder()
                        .type("PRODUCT")
                        .id(p.getId())
                        .title(p.getProductName())
                        .subtitle(p.getCategory() != null ? p.getCategory().name() : "")
                        .image(p.getMainImage())
                        .price("₹" + (p.getDiscountPrice() != null ? p.getDiscountPrice() : p.getPrice()))
                        .build()));

        serviceRepo.searchByNameOrCategory(query)
                .forEach(s -> results.add(GlobalSearchResult.builder()
                        .type("SERVICE")
                        .id(s.getId())
                        .title(s.getServiceName())
                        .subtitle(s.getCategory())
                        .image(s.getServiceImage())
                        .price(null)
                        .build()));

        courseRepo.searchByNameOrCategory(query)
                .forEach(c -> results.add(GlobalSearchResult.builder()
                        .type("COURSE")
                        .id(c.getId())
                        .title(c.getCourseName())
                        .subtitle(c.getCourseCategory())
                        .image(c.getCourseImage())
                        .price("₹" + c.getCoursePrice())
                        .build()));

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Search results fetched")
                .data(results)
                .build();
    }
}