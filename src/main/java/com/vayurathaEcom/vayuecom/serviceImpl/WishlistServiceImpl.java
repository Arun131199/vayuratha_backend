package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.*;
import com.vayurathaEcom.vayuecom.enitity.CartItem;
import com.vayurathaEcom.vayuecom.enitity.ServiceEntity;
import com.vayurathaEcom.vayuecom.enitity.WishlistItem;
import com.vayurathaEcom.vayuecom.repository.CartRepository;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.repository.WishlistRepository;
import com.vayurathaEcom.vayuecom.service.WishlistService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class WishlistServiceImpl implements WishlistService {
    private final WishlistRepository repository;
    private final ServiceRepository serviceRepository;
    private final CartRepository cartRepository;

    @Override
    public ApiResponseDto<?> toggle(Long userId, Long serviceId) {
        ServiceEntity service = serviceRepository.findById(serviceId).orElse(null);
        if(service==null){
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("")
                    .build();
        }

        Optional<WishlistItem> existing = repository.findByUserIdAndServiceEntity_Id(userId, serviceId);
        boolean whislisted;
        String message;

        if(existing.isPresent()){
            repository.delete(existing.get());
            whislisted=false;
            message="'"+service.getServiceName()+"'removed from wishlist'";
            log.info("Wishlist removed: " +"user={}, service={}",userId, serviceId);
        }else {
            WishlistItem item = WishlistItem
                    .builder()
                    .userId(userId)
                    .serviceEntity(service)
                    .build();
            repository.save(item);
            whislisted=true;
            message = "'" + service.getServiceName()+ "' added to wishlist";
            log.info("Wishlist added: " + "user={}, service={}",userId, serviceId);
        }
        long count = repository.countByUserId(userId);

        return ApiResponseDto.builder()
                .statusCode(200)
                .message(message)
                .success(true)
                .data(WishlistToggleResponseDTO.builder()
                        .wishlisted(whislisted)
                        .message(message)
                        .serviceId(serviceId)
                        .serviceName(service.getServiceName())
                        .totalWishlistCount(count)
                        .build()
                )
                .build();
    }

    @Override
    public ApiResponseDto<?> getUserWishList(Long userId) {
        List<WishlistItem> items =repository.findByUserId(userId);

        if (items.isEmpty()) {
            return ApiResponseDto.builder()
                    .success(true)
                    .statusCode(200)
                    .message("Your wishlist is empty")
                    .data(List.of())
                    .build();
        }

        List<WishlistResponseDTO> response =items.stream().map(this::toResponse).toList();
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Wishlist fetched: " +
                        items.size() + " items")
                .data(response)
                .build();
    }

    @Override
    public ApiResponseDto<?> isWishListed(Long userId, Long serviceId) {
        boolean exists = repository.existsByUserIdAndServiceEntity_Id(userId, serviceId);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message(exists
                        ? "Service is in wishlist"
                        : "Service is not in wishlist")
                .data(exists)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> clearWhishList(Long userId) {
        long count = repository.countByUserId(userId);

        if (count == 0) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Wishlist is already empty")
                    .build();
        }
        repository.deleteByUserId(userId);

        log.info("Wishlist cleared for user: {}",userId);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Wishlist cleared " +
                        "(" + count + " items removed)")
                .build();
    }

    @Override
    public ApiResponseDto<?> getWishListCount(Long userId) {
        long count = repository.countByUserId(userId);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Wishlist count fetched")
                .data(count)
                .build();
    }

    public WishlistResponseDTO toResponse(WishlistItem item) {
        ServiceEntity s = item.getServiceEntity();

        return WishlistResponseDTO.builder()
                .id(item.getId())
                .serviceId(s.getId())
                .serviceEntityId(s.getServiceId())
                .serviceName(s.getServiceName())
                .aboutService(s.getAboutService())
                .serviceImage(s.getServiceImage())
                .useCases(s.getUseCases())
                .addedAt(item.getAddedAt())
                .build();
    }

    @Override
    public ApiResponseDto<?> getUserProfileSummary(Long userId){
        List<WishlistItem> wishlistItems =repository.findByUserId(userId);

        List<WishlistResponseDTO> wishlist =
                wishlistItems.stream()
                        .map(this::toResponse)
                        .toList();

        List<CartItem> cartItems =
                cartRepository.findByUserId(userId);

        List<CartItemResponse> cart =
                cartItems.stream()
                        .map(this::toCartResponse)
                        .toList();

        UserProfileSummaryResponse summary =UserProfileSummaryResponse.builder()
                        .userId(userId)
                        .wishlist(wishlist)
                        .wishlistCount(wishlist.size())
                        .cart(cart)
                        .cartCount(cart.size())
                        .build();

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Profile summary fetched")
                .data(summary)
                .build();
    }

    private CartItemResponse toCartResponse(CartItem item) {
        ServiceEntity service = item.getService();

        return CartItemResponse.builder()
                .cartItemId(item.getId())
                .serviceId(service.getId())
                .serviceEntityId(service.getServiceId())
                .serviceName(service.getServiceName())
                .aboutService(service.getAboutService())
                .serviceImage(service.getServiceImage())
                .quantity(item.getQuantity())
                .addedAt(item.getAddedAt())
                .build();
    }
}
