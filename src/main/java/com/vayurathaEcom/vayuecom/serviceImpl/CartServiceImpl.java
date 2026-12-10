package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.CartItemResponse;
import com.vayurathaEcom.vayuecom.DTO.response.CartSummaryResponse;
import com.vayurathaEcom.vayuecom.enitity.CartItem;
import com.vayurathaEcom.vayuecom.enitity.course.CoursesEntity;
import com.vayurathaEcom.vayuecom.repository.CartRepository;
import com.vayurathaEcom.vayuecom.repository.course.CoursesRepository;
import com.vayurathaEcom.vayuecom.service.CartService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import com.vayurathaEcom.vayuecom.enitity.*;
import com.vayurathaEcom.vayuecom.enums.CartItemType;
import com.vayurathaEcom.vayuecom.repository.*;
import java.math.BigDecimal;
@Service
@Slf4j
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final CoursesRepository coursesRepository;

    @Override
    @Transactional
    public ApiResponseDto<?> addToCart(Long userId, CartItemType itemType, Long itemId) {
        ApiResponseDto<?> validation = validateItem(itemType, itemId);
        if (validation != null) {
            return validation;
        }
        CartItem item = cartRepository
                .findByUserIdAndItemTypeAndItemId(userId, itemType, itemId)
                .orElse(null);
        if (item == null) {
            item = CartItem.builder()
                    .userId(userId)
                    .itemType(itemType)
                    .itemId(itemId)
                    .quantity(1)
                    .build();
        } else {
            int newQuantity = item.getQuantity() + 1;
            ApiResponseDto<?> stockValidation = validateQuantity(itemType, itemId, newQuantity);
            if (stockValidation != null) {
                return stockValidation;
            }
            item.setQuantity(newQuantity);
        }
        ApiResponseDto<?> stockValidation = validateQuantity(itemType, itemId, item.getQuantity());
        if (stockValidation != null) {
            return stockValidation;
        }
        CartItem saved = cartRepository.save(item);
        log.info("Cart item added: user={}, type={}, item={}", userId, itemType, itemId);
        return response(
                true,
                200,
                "Item added to cart",
                toCartResponse(saved)
        );
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateQuantity(Long userId, CartItemType itemType, Long itemId, Integer quantity) {
        if (quantity == null || quantity <= 0) {
            return response(false, 400, "Quantity must be greater than zero", null);
        }
        CartItem item = cartRepository
                .findByUserIdAndItemTypeAndItemId(userId, itemType, itemId)
                .orElse(null);

        if (item == null) {
            return response(false, 404, "Cart item not found", null);
        }
        ApiResponseDto<?> validation = validateQuantity(itemType, itemId, quantity);

        if (validation != null) {
            return validation;
        }
        item.setQuantity(quantity);
        CartItem updated = cartRepository.save(item);
        return response(
                true,
                200,
                "Cart quantity updated",
                toCartResponse(updated)
        );
    }

    @Override
    @Transactional
    public ApiResponseDto<?> removeFromCart(Long userId, CartItemType itemType, Long itemId) {
        CartItem item = cartRepository.findByUserIdAndItemTypeAndItemId(userId, itemType, itemId).orElse(null);
        if (item == null) {
            return response(false, 404, "Item not found in cart", null);
        }
        cartRepository.delete(item);
        log.info("Cart item removed: user={}, type={}, item={}", userId, itemType, itemId);
        return response(true, 200, "Item removed from cart", null);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getUserCart(Long userId) {
        List<CartItemResponse> items = cartRepository
                .findByUserIdOrderByAddedAtDesc(userId)
                .stream()
                .map(this::toCartResponse)
                .toList();

        BigDecimal total = items.stream()
                .map(CartItemResponse::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return response(
                true,
                200,
                items.isEmpty() ? "Your cart is empty" : "Cart fetched successfully",
                new CartSummaryResponse(items, total, items.size())
        );
    }

    @Override
    @Transactional
    public ApiResponseDto<?> clearCart(Long userId) {
        long count = cartRepository.countByUserId(userId);
        if (count == 0) {
            return response(true, 200, "Cart is already empty", 0);
        }
        cartRepository.deleteByUserId(userId);
        log.info("Cart cleared for user={}", userId);
        return response(
                true,
                200,
                count + " cart items removed",
                count
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> getCartCount(Long userId) {
        long count = cartRepository.countByUserId(userId);
        return response(true, 200, "Cart count fetched", count);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<?> isInCart(Long userId, CartItemType itemType, Long itemId) {
        boolean exists = cartRepository.existsByUserIdAndItemTypeAndItemId(userId, itemType, itemId);
        return response(
                true,
                200,
                exists ? "Item is in cart" : "Item is not in cart",
                exists
        );
    }

    private ApiResponseDto<?> validateItem(CartItemType itemType, Long itemId) {
        if (itemType == null || itemId == null || itemId <= 0) {
            return response(false, 400, "Invalid item type or ID", null);
        }
        switch (itemType) {
            case PRODUCTS -> {
                ProductEntity product = productRepository
                        .findById(itemId)
                        .orElse(null);
                if (product == null) {
                    return response(false, 404, "Product not found", null);
                }
                if (!product.isActive()) {
                    return response(false, 400, "Product is inactive", null);
                }
                if (product.getStock() == null || product.getStock() <= 0) {
                    return response(false, 400, "Product is out of stock", null);
                }
            }

            case COURSES -> {
                CoursesEntity course = coursesRepository
                        .findById(itemId)
                        .orElse(null);

                if (course == null) {
                    return response(false, 404, "Course not found", null);
                }

                if (course.getCourseStatus() == null ||
                        !"ACTIVE".equals(course.getCourseStatus().name())) {
                    return response(false, 400, "Course is not available", null);
                }
            }
        }

        return null;
    }

    private ApiResponseDto<?> validateQuantity(CartItemType itemType, Long itemId, Integer quantity) {
        if (itemType == CartItemType.PRODUCTS) {
            ProductEntity product = productRepository
                    .findById(itemId)
                    .orElse(null);

            if (product == null) {
                return response(false, 404, "Product not found", null);
            }

            if (product.getStock() == null || quantity > product.getStock()) {
                return response(
                        false,
                        400,
                        "Only " + product.getStock() + " items are available",
                        null
                );
            }
        }

        return null;
    }

    public CartItemResponse toCartResponse(CartItem item) {
        String itemCode;
        String itemName;
        String description;
        String image;
        BigDecimal unitPrice;

        if (item.getItemType() == CartItemType.PRODUCTS) {
            ProductEntity product = productRepository
                    .findById(item.getItemId())
                    .orElse(null);

            if (product == null) {
                itemName = "Product no longer available";
                itemCode = null;
                description = null;
                image = null;
                unitPrice = BigDecimal.ZERO;
            } else {
                itemCode = product.getProductId();
                itemName = product.getProductName();
                description = product.getDescription();
                image = product.getMainImage();

                unitPrice = product.getDiscountPrice() != null
                        && product.getDiscountPrice().compareTo(BigDecimal.ZERO) > 0
                        ? product.getDiscountPrice()
                        : product.getPrice();
            }

        } else {
            CoursesEntity course = coursesRepository
                    .findById(item.getItemId())
                    .orElse(null);
            if (course == null) {
                itemName = "Course no longer available";
                itemCode = null;
                description = null;
                image = null;
                unitPrice = BigDecimal.ZERO;
            } else {
                itemCode = course.getCourseId();
                itemName = course.getCourseName();
                description = course.getCourseDescription();
                image = course.getCourseImage();
                unitPrice = course.getCoursePrice();
            }
        }

        if (unitPrice == null) {
            unitPrice = BigDecimal.ZERO;
        }

        BigDecimal subtotal = unitPrice.multiply(
                BigDecimal.valueOf(item.getQuantity())
        );

        return CartItemResponse.builder()
                .cartItemId(item.getId())
                .itemId(item.getItemId())
                .itemType(item.getItemType())
                .itemCode(itemCode)
                .itemName(itemName)
                .description(description)
                .image(image)
                .unitPrice(unitPrice)
                .quantity(item.getQuantity())
                .subtotal(subtotal)
                .addedAt(item.getAddedAt())
                .updatedAt(item.getUpdatedAt())
                .build();
    }

    private ApiResponseDto<?> response(boolean success, int statusCode, String message, Object data) {
        return ApiResponseDto.builder()
                .success(success)
                .statusCode(statusCode)
                .message(message)
                .data(data)
                .build();
    }
}
