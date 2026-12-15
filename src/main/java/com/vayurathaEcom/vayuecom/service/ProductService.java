package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;

public interface ProductService {
    ApiResponseDto<?> createProduct(ProductRequestDTO dto,MultipartFile mainImage,List<MultipartFile> images,MultipartFile video);

    ApiResponseDto<?> updateProduct(Long id,ProductRequestDTO dto,MultipartFile mainImage,List<MultipartFile> images,MultipartFile video);

    ApiResponseDto<?> deleteProduct(Long id);

    ApiResponseDto<?> getAllProducts(Long userId);

    ApiResponseDto<?> getProductById(Long id, Long userId);

    ApiResponseDto<?> updateStock(Long id, UpdateStockRequest request);

    ApiResponseDto<?> addReview(Long productId, ProductReviewRequest request, org.springframework.web.multipart.MultipartFile image);

    ApiResponseDto<?> editReview(Long reviewId,AdminReviewEditRequest request);

    ApiResponseDto<?> getProductReviews(Long productId);

    ApiResponseDto<?> deleteReview(Long reviewId);

    ApiResponseDto<?> placeOrder( PlaceOrderRequest request);


    ApiResponseDto<?> getUserOrders(Long userId);

    ApiResponseDto<?> getOrderById(Long orderId);

    ApiResponseDto<?> getAllOrders();

    ApiResponseDto<?> updateOrderStatus(Long orderId,UpdateOrderStatusRequest request);

    ApiResponseDto<?> getOrderTracking(Long orderId);

    ByteArrayInputStream exportBuyers(ExportType exportType);
    ByteArrayInputStream exportOrders(ExportType exportType);

    ApiResponseDto<?> getNewArrivals(Long userId);
    ApiResponseDto<?> markAsNewArrival(Long id, Integer days);
    ApiResponseDto<?> removeFromNewArrival(Long id);

    ApiResponseDto<?> getProductStats();
    ApiResponseDto<?> getArchivedProducts();
    ApiResponseDto<?> restoreProduct(Long id);
    ApiResponseDto<?> cancelOrder(Long orderId, Long userId, String reason);
    com.vayurathaEcom.vayuecom.component.imports.ImportResult<Order> importOrders(MultipartFile file);


}
