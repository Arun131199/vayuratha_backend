package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.CartItemResponse;
import com.vayurathaEcom.vayuecom.enitity.CartItem;
import com.vayurathaEcom.vayuecom.enitity.ServiceEntity;
import com.vayurathaEcom.vayuecom.repository.CartRepository;
import com.vayurathaEcom.vayuecom.repository.ServiceRepository;
import com.vayurathaEcom.vayuecom.service.CartService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

    private final CartRepository cartRepository;
    private final ServiceRepository serviceRepository;
    @Override
    public ApiResponseDto<?> addToCart(Long userId, Long serviceId) {
        ServiceEntity service =serviceRepository.findById(serviceId).orElse(null);
        if (service == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Service not found")
                    .build();
        }
        if (cartRepository
                .existsByUserIdAndServiceId(
                        userId, serviceId)) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(409)
                    .message("'" +
                            service.getServiceName() +
                            "' is already in your cart")
                    .build();
        }

        CartItem item = CartItem.builder().userId(userId).service(service).quantity(1).build();
        CartItem saved = cartRepository.save(item);
        log.info("Cart added: user={}, service={}",
                userId, serviceId);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("'" +
                        service.getServiceName() +
                        "' added to cart")
                .data(toCartResponse(saved))
                .build();

    }

    @Override
    @Transactional
    public ApiResponseDto<?> removeFromCart(Long userId, Long serviceId) {
        Optional<CartItem> item = cartRepository.findByUserIdAndServiceId(userId, serviceId);
        if (item.isEmpty()) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Item not found in cart")
                    .build();
        }

        String serviceName = item.get().getService().getServiceName();
        cartRepository.delete(item.get());
        log.info("Cart removed: user={}, service={}",
                userId, serviceId);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("'" + serviceName +
                        "' removed from cart")
                .build();
    }

    @Override
    public ApiResponseDto<?> getUserCart(Long userId) {
        List<CartItem> items =cartRepository.findByUserId(userId);
        if (items.isEmpty()) {
            return ApiResponseDto.builder()
                    .success(true)
                    .statusCode(200)
                    .message("Your cart is empty")
                    .data(List.of())
                    .build();
        }
        List<CartItemResponse> response =items.stream().map(this::toCartResponse).toList();
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Cart fetched: " +
                        items.size() + " items")
                .data(response)
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> clearCart(Long userId) {
        long count =cartRepository.countByUserId(userId);
        if (count == 0) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(404)
                    .message("Cart is already empty")
                    .build();
        }
        cartRepository.deleteByUserId(userId);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Cart cleared " +
                        "(" + count + " items removed)")
                .build();
    }

    @Override
    public ApiResponseDto<?> getCartCount(Long userId) {
        long count =cartRepository.countByUserId(userId);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Cart count fetched")
                .data(count)
                .build();
    }

    @Override
    public ApiResponseDto<?> isInCart(Long userId, Long serviceId) {
        boolean exists = cartRepository.existsByUserIdAndServiceId(userId, serviceId);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message(exists
                        ? "Service is in cart"
                        : "Service is not in cart")
                .data(exists)
                .build();
    }

    public CartItemResponse toCartResponse(CartItem item) {

        ServiceEntity s = item.getService();

        return CartItemResponse.builder()
                .cartItemId(item.getId())
                .serviceId(s.getId())
                .serviceEntityId(s.getServiceId())
                .serviceName(s.getServiceName())
                .aboutService(s.getAboutService())
                .serviceImage(s.getServiceImage())
                .quantity(item.getQuantity())
                .addedAt(item.getAddedAt())
                .build();
    }
}
