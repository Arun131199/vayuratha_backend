package com.vayurathaEcom.vayuecom.serviceImpl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.GoogleReviewResponse;
import com.vayurathaEcom.vayuecom.service.GoogleReviewService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class GoogleReviewServiceImpl implements GoogleReviewService {

    @Value("${google.places.api-key}")
    private String apiKey;

    @Value("${google.places.place-id}")
    private String placeId;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private volatile GoogleReviewResponse cachedReviews;

    @Override
    public ApiResponseDto<?> getReviews() {
        if (cachedReviews == null) {
            refreshReviews();
        }

        if (cachedReviews == null) {
            return ApiResponseDto.builder()
                    .success(false)
                    .statusCode(503)
                    .message("Unable to fetch reviews at this time")
                    .build();
        }

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Reviews fetched successfully")
                .data(cachedReviews)
                .build();
    }

    // Refresh once every 6 hours — avoids excessive Places API billing while keeping reviews reasonably fresh
    @Scheduled(fixedRate = 6 * 60 * 60 * 1000)
    public void refreshReviews() {
        try {
            String url = "https://places.googleapis.com/v1/places/" + placeId;

            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Goog-Api-Key", apiKey);
            headers.set("X-Goog-FieldMask", "rating,userRatingCount,reviews,googleMapsUri");

            HttpEntity<String> entity = new HttpEntity<>(headers);
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);

            JsonNode root = objectMapper.readTree(response.getBody());

            List<GoogleReviewResponse.ReviewItem> items = new ArrayList<>();
            if (root.has("reviews")) {
                for (JsonNode r : root.get("reviews")) {
                    items.add(GoogleReviewResponse.ReviewItem.builder()
                            .authorName(r.path("authorAttribution").path("displayName").asText(""))
                            .authorPhotoUrl(r.path("authorAttribution").path("photoUri").asText(""))
                            .rating(r.path("rating").asInt(0))
                            .text(r.path("text").path("text").asText(""))
                            .relativeTime(r.path("relativePublishTimeDescription").asText(""))
                            .publishTime(r.path("publishTime").asText(""))
                            .build());
                }
            }

            cachedReviews = GoogleReviewResponse.builder()
                    .overallRating(root.path("rating").asDouble(0))
                    .totalReviews(root.path("userRatingCount").asInt(0))
                    .reviews(items)
                    .googleMapsUri(root.path("googleMapsUri").asText(""))
                    .build();

            log.info("Google reviews refreshed: {} reviews, rating {}", items.size(), cachedReviews.getOverallRating());
        } catch (Exception e) {
            log.error("Failed to fetch Google reviews: {}", e.getMessage());
        }
    }
}