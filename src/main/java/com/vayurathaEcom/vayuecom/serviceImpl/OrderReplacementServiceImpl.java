package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.OrderReplacementResponse;
import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enitity.OrderReplacement;
import com.vayurathaEcom.vayuecom.enums.ReplacementStatus;
import com.vayurathaEcom.vayuecom.repository.OrderReplacementRepository;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import com.vayurathaEcom.vayuecom.service.EmailService;
import com.vayurathaEcom.vayuecom.service.OrderReplacementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderReplacementServiceImpl implements OrderReplacementService {
    private final EmailService emailService;
    private final OrderReplacementRepository repository;
    private final OrderRepository orderRepo;
    private final CloudinaryServiceImpl cloudinary;

    private String generateReplacementId() {
        long count = repository.count() + 1;
        String id;
        do {
            id = String.format("REP%04d", count);
            count++;
        } while (repository.existsByReplacementId(id));
        return id;
    }

    @Override
    @Transactional
    public ApiResponseDto<?> createReplacement(Long orderId, Long userId, String reason, List<MultipartFile> images) {
        Order order = orderRepo.findById(orderId).orElse(null);

        if (order == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Order not found").build();
        }

        if (!order.getUserId().equals(userId)) {
            return ApiResponseDto.builder().success(false).statusCode(403).message("You are not authorized for this order").build();
        }

        List<String> imageUrls = new ArrayList<>();
        if (images != null) {
            for (MultipartFile file : images) {
                if (file != null && !file.isEmpty()) {
                    imageUrls.add(cloudinary.uploadFile(file, "replacements"));
                }
            }
        }

        OrderReplacement replacement = OrderReplacement.builder()
                .replacementId(generateReplacementId())
                .order(order)
                .userId(userId)
                .reason(reason)
                .images(imageUrls)
                .status(ReplacementStatus.PENDING)
                .build();

        repository.save(replacement);

        try {
            emailService.sendEmail(
                    order.getCustomerEmail(),
                    "Replacement Request Received — " + replacement.getReplacementId(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.replacementRequested(order.getCustomerName(), order.getOrderId(), replacement.getReplacementId())
            );
        } catch (Exception e) {
            log.error("Failed to send replacement-requested email: {}", e.getMessage());
        }
        log.info("Replacement request created: {}", replacement.getReplacementId());

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(201)
                .message("Replacement request submitted successfully")
                .data(toResponse(replacement))
                .build();
    }

    @Override
    public ApiResponseDto<?> getMyReplacements(Long userId) {
        List<OrderReplacement> list = repository.findByUserId(userId);
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Replacements fetched successfully")
                .data(list.stream().map(this::toResponse).toList())
                .build();
    }

    @Override
    public ApiResponseDto<?> getAllReplacements() {
        List<OrderReplacement> list = repository.findAll().stream()
                .sorted(java.util.Comparator.comparing(OrderReplacement::getId))
                .toList();
        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Replacements fetched successfully")
                .data(list.stream().map(this::toResponse).toList())
                .build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateStatus(Long id, ReplacementStatus status, String adminNotes) {
        OrderReplacement replacement = repository.findById(id).orElse(null);
        if (replacement == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Replacement request not found").build();
        }

        com.vayurathaEcom.vayuecom.util.StatusRules.check(com.vayurathaEcom.vayuecom.util.StatusRules.REPLACEMENT, replacement.getStatus(), status);
        replacement.setStatus(status);
        if (adminNotes != null && !adminNotes.isBlank()) {
            replacement.setAdminNotes(adminNotes);
        }
        repository.save(replacement);
        try {
            emailService.sendEmail(
                    replacement.getOrder().getCustomerEmail(),
                    "Replacement Update — " + replacement.getReplacementId(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.statusUpdate(replacement.getOrder().getCustomerName(), replacement.getReplacementId(), status.name())
            );
        } catch (Exception e) {
            log.error("Failed to send replacement-status email: {}", e.getMessage());
        }


        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Replacement status updated successfully")
                .data(toResponse(replacement))
                .build();
    }

    private OrderReplacementResponse toResponse(OrderReplacement r) {
        return OrderReplacementResponse.builder()
                .id(r.getId())
                .replacementId(r.getReplacementId())
                .orderId(r.getOrder().getOrderId())
                .reason(r.getReason())
                .images(r.getImages())
                .status(r.getStatus())
                .adminNotes(r.getAdminNotes())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }
}
