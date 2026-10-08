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

    @Scheduled(fixedRate = 6 * 60 * 60 * 1000)
    public void refreshReviews() {
        try {
            if (apiKey == null || apiKey.isBlank()) {
                log.error("Google Places API key is not configured");
                return;
            }
            if (placeId == null || placeId.isBlank()) {
                log.error("Google Places place ID is not configured");
                return;
            }
            String url = "https://places.googleapis.com/v1/places/" + placeId;
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Goog-Api-Key", apiKey);
            headers.set("X-Goog-FieldMask", "rating,userRatingCount,reviews,googleMapsUri");
            HttpEntity<String> entity = new HttpEntity<>(headers);
            ResponseEntity<String> response =
                    restTemplate.exchange(
                            url,
                            HttpMethod.GET,
                            entity,
                            String.class
                    );

            if (!response.getStatusCode().is2xxSuccessful()) {
                log.error(
                        "Google Places API returned HTTP status: {}",
                        response.getStatusCode()
                );
                return;
            }

            String responseBody = response.getBody();

            if (responseBody == null || responseBody.isBlank()) {
                log.error("Google Places API returned an empty response");
                return;
            }

            JsonNode root = objectMapper.readTree(responseBody);
            List<GoogleReviewResponse.ReviewItem> items = new ArrayList<>();
            JsonNode reviewsNode = root.path("reviews");
            if (reviewsNode.isArray()) {
                for (JsonNode review : reviewsNode) {
                    String authorName = review
                                    .path("authorAttribution")
                                    .path("displayName")
                                    .asText("");

                    String authorPhotoUrl = review
                                    .path("authorAttribution")
                                    .path("photoUri")
                                    .asText("");

                    int rating = review.path("rating").asInt(0);

                    String text = review
                                    .path("text")
                                    .path("text")
                                    .asText("");

                    String relativeTime = review
                                    .path("relativePublishTimeDescription")
                                    .asText("");

                    String publishTime = review
                                    .path("publishTime")
                                    .asText("");

                    items.add(GoogleReviewResponse.ReviewItem.builder()
                                    .authorName(authorName)
                                    .authorPhotoUrl(authorPhotoUrl)
                                    .rating(rating)
                                    .text(text)
                                    .relativeTime(relativeTime)
                                    .publishTime(publishTime)
                                    .build()
                    );
                }
            }

            GoogleReviewResponse newReviews =
                    GoogleReviewResponse.builder()
                            .overallRating(
                                    root.path("rating").asDouble(0)
                            )
                            .totalReviews(
                                    root.path("userRatingCount").asInt(0)
                            )
                            .reviews(items)
                            .googleMapsUri(
                                    root.path("googleMapsUri").asText("")
                            )
                            .build();


            cachedReviews = newReviews;

            log.info(
                    "Google reviews refreshed successfully: {} reviews, rating {}",
                    items.size(),
                    newReviews.getOverallRating()
            );

        } catch (Exception e) {

            /*
             * Do NOT clear cachedReviews here.
             *
             * If Google temporarily fails, the application
             * can continue serving the previous cached reviews.
             */
            log.error(
                    "Failed to refresh Google reviews: {}",
                    e.getMessage(),
                    e
            );
        }
    }
}
