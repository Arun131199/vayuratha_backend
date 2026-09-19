package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class GoogleReviewResponse {
    private double overallRating;
    private int totalReviews;
    private List<ReviewItem> reviews;
    private String googleMapsUri;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ReviewItem {
        private String authorName;
        private String authorPhotoUrl;
        private int rating;
        private String text;
        private String relativeTime;
        private String publishTime;
    }
}