package com.vayurathaEcom.vayuecom.serviceImpl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vayurathaEcom.vayuecom.DTO.request.TestimonialRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.Testimonial;
import com.vayurathaEcom.vayuecom.repository.TestimonialRepository;
import com.vayurathaEcom.vayuecom.service.TestimonialService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TestimonialServiceImpl implements TestimonialService {

    private final TestimonialRepository testimonialRepository;

    @Value("${google.places.api-key}")
    private String apiKey;

    @Value("${google.places.place-id}")
    private String placeId;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public ApiResponseDto<?> getAll() {
        List<Testimonial> list = testimonialRepository.findAll();
        return ApiResponseDto.builder().success(true).statusCode(200).message("Testimonials fetched successfully").data(list).build();
    }

    @Override
    public ApiResponseDto<?> getVisible() {
        List<Testimonial> list = testimonialRepository.findByIsVisibleTrue();
        return ApiResponseDto.builder().success(true).statusCode(200).message("Testimonials fetched successfully").data(list).build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> create(TestimonialRequest request) {
        Testimonial testimonial = Testimonial.builder()
                .authorName(request.getAuthorName())
                .authorPhotoUrl(request.getAuthorPhotoUrl())
                .rating(request.getRating())
                .text(request.getText())
                .source("MANUAL")
                .isVisible(request.getIsVisible() != null ? request.getIsVisible() : true)
                .build();

        testimonialRepository.save(testimonial);
        return ApiResponseDto.builder().success(true).statusCode(201).message("Testimonial created successfully").data(testimonial).build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> update(Long id, TestimonialRequest request) {
        Testimonial testimonial = testimonialRepository.findById(id).orElse(null);
        if (testimonial == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Testimonial not found").build();
        }

        testimonial.setAuthorName(request.getAuthorName());
        testimonial.setAuthorPhotoUrl(request.getAuthorPhotoUrl());
        testimonial.setRating(request.getRating());
        testimonial.setText(request.getText());
        if (request.getIsVisible() != null) {
            testimonial.setIsVisible(request.getIsVisible());
        }

        testimonialRepository.save(testimonial);
        return ApiResponseDto.builder().success(true).statusCode(200).message("Testimonial updated successfully").data(testimonial).build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> toggleVisibility(Long id) {
        Testimonial testimonial = testimonialRepository.findById(id).orElse(null);
        if (testimonial == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Testimonial not found").build();
        }
        testimonial.setIsVisible(!testimonial.getIsVisible());
        testimonialRepository.save(testimonial);
        return ApiResponseDto.builder().success(true).statusCode(200).message("Visibility toggled successfully").data(testimonial).build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> delete(Long id) {
        Testimonial testimonial = testimonialRepository.findById(id).orElse(null);
        if (testimonial == null) {
            return ApiResponseDto.builder().success(false).statusCode(404).message("Testimonial not found").build();
        }
        testimonialRepository.delete(testimonial);
        return ApiResponseDto.builder().success(true).statusCode(200).message("Testimonial deleted successfully").build();
    }

    @Override
    @Transactional
    public ApiResponseDto<?> importFromGoogle() {
        try {
            String url = "https://places.googleapis.com/v1/places/" + placeId;

            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Goog-Api-Key", apiKey);
            headers.set("X-Goog-FieldMask", "reviews");

            HttpEntity<String> entity = new HttpEntity<>(headers);
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);

            JsonNode root = objectMapper.readTree(response.getBody());
            int importedCount = 0;

            if (root.has("reviews")) {
                for (JsonNode r : root.get("reviews")) {
                    String googleReviewId = r.path("name").asText();

                    if (testimonialRepository.existsByGoogleReviewId(googleReviewId)) {
                        continue; // already imported, skip duplicate
                    }

                    Testimonial testimonial = Testimonial.builder()
                            .authorName(r.path("authorAttribution").path("displayName").asText(""))
                            .authorPhotoUrl(r.path("authorAttribution").path("photoUri").asText(""))
                            .rating(r.path("rating").asInt(5))
                            .text(r.path("text").path("text").asText(""))
                            .source("GOOGLE")
                            .isVisible(true)
                            .googleReviewId(googleReviewId)
                            .build();

                    testimonialRepository.save(testimonial);
                    importedCount++;
                }
            }

            return ApiResponseDto.builder()
                    .success(true)
                    .statusCode(200)
                    .message("Imported " + importedCount + " new review(s) from Google")
                    .data(testimonialRepository.findAll())
                    .build();
        } catch (org.springframework.web.client.HttpClientErrorException.Forbidden e) {
            log.error("Google refused the review import: {}", e.getMessage());
            return ApiResponseDto.builder().success(false).statusCode(502)
                    .message("Google refused the request. Check that the Places API (New) is turned on for the Google API key")
                    .build();
        } catch (Exception e) {
            log.error("Failed to import Google reviews: {}", e.getMessage());
            // Google failed, not this server: 502
            return ApiResponseDto.builder().success(false).statusCode(502).message("Could not get reviews from Google. Please try again").build();
        }
    }
}