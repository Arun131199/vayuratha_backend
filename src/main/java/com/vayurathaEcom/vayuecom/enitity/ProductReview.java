package com.vayurathaEcom.vayuecom.enitity;


import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "product_reviews",uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "product_id"}))
public class ProductReview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_name", nullable = false)
    private String userName;

    @Column(name = "user_email")
    private String userEmail;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id",nullable = false)
    private ProductEntity product;

    @Column(nullable = false)
    private Integer rating; // 1-5

    @Column(name = "user_profile_image")
    private String userProfileImage;

    @Column(columnDefinition = "TEXT")
    private String review;

    @Column(name = "admin_reply",columnDefinition = "TEXT")
    private String adminReply;

    @Column(name = "is_verified")
    @Builder.Default
    private boolean isVerified = false;

    @Column(name = "image_url")
    private String imageUrl;

    /** Photos and videos added with the review, in the order the customer picked them. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "product_review_media", schema = "ecom", joinColumns = @JoinColumn(name = "review_id"))
    @OrderColumn(name = "position")
    @Builder.Default
    private java.util.List<ReviewMedia> media = new java.util.ArrayList<>();

    /** The delivered order that proves this customer bought the product. */
    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "admin_replied_at")
    private LocalDateTime adminRepliedAt;

    @Column(name = "is_visible")
    @Builder.Default
    private boolean isVisible = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
