
package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.WishlistResponseDTO;
import com.vayurathaEcom.vayuecom.DTO.response.WishlistToggleResponseDTO;
import com.vayurathaEcom.vayuecom.enitity.*;
import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import com.vayurathaEcom.vayuecom.enums.WishlistItemType;
import com.vayurathaEcom.vayuecom.repository.*;
import com.vayurathaEcom.vayuecom.repository.course.CoursesRepository;
import com.vayurathaEcom.vayuecom.service.WishlistService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class WishlistServiceImpl implements WishlistService {

    private final WishlistRepository repository;
    private final ProductRepository productRepository;
    private final ServiceRepository serviceRepository;
    private final CoursesRepository coursesRepository;
    private final com.vayurathaEcom.vayuecom.repository.services.ServicePackageRepository packageRepository;

    @Override
    @Transactional
    public ApiResponseDto<?> toggle(Long userId, WishlistItemType itemType, Long itemId) {
        String itemName = getItemName(itemType, itemId);
        if (itemName == null) {
            return response(false, 404, "Item not found", null);
        }
        var existing = repository.findByUserIdAndItemTypeAndItemId(userId, itemType, itemId);
        boolean wishlisted;
        String message;
        if (existing.isPresent()) {
            repository.delete(existing.get());
            wishlisted = false;
            message = itemName + " removed from wishlist";
            log.info("Wishlist removed: user={}, type={}, item={}", userId, itemType, itemId);
        } else {
            WishlistItem item = WishlistItem.builder()
                    .userId(userId)
                    .itemType(itemType)
                    .itemId(itemId)
                    .build();
            repository.save(item);
            wishlisted = true;
            message = itemName + " added to wishlist";
            log.info("Wishlist added: user={}, type={}, item={}", userId, itemType, itemId);
        }

        long count = repository.countByUserId(userId);
        WishlistToggleResponseDTO data =
                WishlistToggleResponseDTO.builder()
                        .wishlisted(wishlisted)
                        .itemId(itemId)
                        .itemType(itemType)
                        .itemName(itemName)
                        .message(message)
                        .totalWishlistCount(count)
                        .build();

        return response(true, 200, message, data);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getUserWishList(Long userId) {
        List<WishlistItem> items = repository.findByUserIdOrderByAddedAtDesc(userId);
        List<WishlistResponseDTO> wishlist = items.stream()
                .map(this::toResponse)
                .toList();
        return response(
                true,
                200,
                wishlist.isEmpty()
                        ? "Your wishlist is empty"
                        : "Wishlist fetched successfully",
                wishlist
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> isWishListed(Long userId, WishlistItemType itemType, Long itemId) {
        boolean exists = repository.existsByUserIdAndItemTypeAndItemId(userId, itemType, itemId);
        return response(
                true,
                200,
                exists ? "Item is in wishlist" : "Item is not in wishlist",
                exists
        );
    }

    @Override
    @Transactional
    public ApiResponseDto<?> remove(Long userId, WishlistItemType itemType, Long itemId) {
        var existing = repository.findByUserIdAndItemTypeAndItemId(userId, itemType, itemId);
        if (existing.isEmpty()) {
            return response(false, 404, "Wishlist item not found", null);
        }
        repository.delete(existing.get());
        long count = repository.countByUserId(userId);
        return response(
                true,
                200,
                "Item removed from wishlist",
                count
        );
    }

    @Override
    @Transactional
    public ApiResponseDto<?> clearWhishList(Long userId) {
        long count = repository.countByUserId(userId);
        if (count == 0) {
            return response(
                    true, 200, "Wishlist is already empty", 0
            );
        }
        repository.deleteByUserId(userId);
        log.info("Wishlist cleared for user={}", userId);
        return response(
                true,
                200,
                "Wishlist cleared successfully. " + count + " items removed",
                count
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getWishListCount(Long userId) {
        long count = repository.countByUserId(userId);
        return response(true, 200, "Wishlist count fetched", count);
    }

    public WishlistResponseDTO toResponse(WishlistItem item) {
        WishlistResponseDTO.WishlistResponseDTOBuilder builder = WishlistResponseDTO.builder()
                        .id(item.getId())
                        .itemId(item.getItemId())
                        .itemType(item.getItemType())
                        .addedAt(item.getAddedAt());

        switch (item.getItemType()) {
            case PRODUCTS -> {
                ProductEntity product = productRepository.findById(item.getItemId()).orElse(null);
                if (product == null) {
                    return builder
                            .itemName("Product no longer available")
                            .build();
                }

                builder
                        .itemCode(product.getProductId())
                        .itemName(product.getProductName())
                        .description(product.getDescription())
                        .image(product.getMainImage())
                        .price(product.getPrice())
                        .discountPrice(product.getDiscountPrice())
                        .category(product.getCategory())
                        .brand(product.getBrand())
                        .highlights(product.getHighlights());
            }

            case SERVICE -> {
                ServiceEntity service = serviceRepository.findById(item.getItemId()).orElse(null);
                if (service == null) {
                    return builder
                            .itemName("Service no longer available")
                            .build();
                }

                builder.itemCode(service.getServiceId())
                        .itemName(service.getServiceName())
                        .description(service.getAboutService())
                        .image(service.getServiceImage())
                        .price(startingPrice(service))
                        .category(service.getCategory())
                        .highlights(service.getUseCases());
            }

            case COURSES -> {
                CoursesEntity course = coursesRepository.findById(item.getItemId()).orElse(null);
                if (course == null) {
                    return builder
                            .itemName("Course no longer available")
                            .build();
                }

                builder.itemCode(course.getCourseId())
                        .itemName(course.getCourseName())
                        .description(course.getCourseDescription())
                        .image(course.getCourseImage())
                        .price(course.getCoursePrice())
                        .category(course.getCourseCategory())
                        .highlights(course.getCourseHighlights());
            }
        }

        return builder.build();
    }


    /** "From" price of a service: its cheapest active package, else its base price. */
    private java.math.BigDecimal startingPrice(ServiceEntity service) {
        return packageRepository.findByService_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(service.getId()).stream()
                .map(com.vayurathaEcom.vayuecom.enitity.services.ServicePackage::getPrice)
                .filter(java.util.Objects::nonNull)
                .min(java.math.BigDecimal::compareTo)
                .orElse(service.getBasePrice());
    }

    private String getItemName(WishlistItemType itemType, Long itemId) {
        return switch (itemType) {
            case PRODUCTS -> productRepository.findById(itemId)
                    .map(ProductEntity::getProductName)
                    .orElse(null);
            case SERVICE -> serviceRepository.findById(itemId)
                    .map(ServiceEntity::getServiceName)
                    .orElse(null);

            case COURSES -> coursesRepository.findById(itemId)
                    .map(CoursesEntity::getCourseName)
                    .orElse(null);
        };
    }

    private ApiResponseDto<?> response(boolean success, int statusCode, String message, Object data) {
        return ApiResponseDto.builder()
                .success(success)
                .statusCode(statusCode)
                .message(message)
                .data(data)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getUserProfileSummary(Long userId) {
        List<WishlistItem> items = repository.findByUserIdOrderByAddedAtDesc(userId);
        List<WishlistResponseDTO> wishlist = items.stream()
                .map(this::toResponse)
                .toList();
        return response(
                true,
                200,
                "Wishlist profile summary fetched",
                wishlist
        );
    }
}
