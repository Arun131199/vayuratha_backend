package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ProductReviewResponse {
    private Long id;
    private Long userId;
    private String userName;
    private String userEmail;
    private Integer rating;
    private String review;
    private String adminReply;
    private String imageUrl;
    private String userProfileImage;
    private boolean isVerified;
    private boolean isVisible;
    private LocalDateTime createdAt;
    private Long productId;
    private String productName;
    private String productImage;
    /** Photos and videos, each {url, mediaType}. Old reviews show their single photo here too. */
    private java.util.List<com.vayurathaEcom.vayuecom.enitity.ReviewMedia> media;
    private Long orderId;
    private LocalDateTime adminRepliedAt;
}
