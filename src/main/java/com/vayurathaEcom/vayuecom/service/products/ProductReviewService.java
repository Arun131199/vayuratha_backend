package com.vayurathaEcom.vayuecom.service.products;

import com.vayurathaEcom.vayuecom.DTO.request.ProductReviewRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ProductReviewResponse;
import com.vayurathaEcom.vayuecom.enitity.ProductEntity;
import com.vayurathaEcom.vayuecom.enitity.ProductReview;
import com.vayurathaEcom.vayuecom.enitity.ReviewMedia;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.OrderStatus;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import com.vayurathaEcom.vayuecom.repository.ProductRepository;
import com.vayurathaEcom.vayuecom.repository.ProductReviewRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Product reviews: only a customer whose order with the product was delivered can review it,
 * with up to {@link #MAX_PHOTOS} photos and {@link #MAX_VIDEOS} videos. Staff can reply, hide or delete.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductReviewService {

    public static final int MAX_PHOTOS = 5;
    public static final int MAX_VIDEOS = 2;
    private static final long MAX_PHOTO_BYTES = 10L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 50L * 1024 * 1024;
    private static final int MAX_TEXT = 2000;

    private final ProductReviewRepository reviewRepo;
    private final ProductRepository productRepo;
    private final OrderRepository orderRepo;
    private final UserRepository userRepo;
    private final CloudinaryService cloudinary;
    private final ExpoPushService expoPushService;

    // ---------- customer ----------

    /** Whether this customer may review the product now, and why not if they may not. */
    @Transactional(readOnly = true)
    public Map<String, Object> eligibility(Long productId, Long userId) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("maxPhotos", MAX_PHOTOS);
        out.put("maxVideos", MAX_VIDEOS);
        if (userId == null) {
            out.put("canReview", false);
            out.put("reason", "LOGIN_REQUIRED");
            out.put("message", "Please login to write a review");
            return out;
        }
        if (reviewRepo.existsByUserIdAndProductId(userId, productId)) {
            out.put("canReview", false);
            out.put("reason", "ALREADY_REVIEWED");
            out.put("message", "You have already reviewed this product");
            return out;
        }
        if (deliveredOrderId(userId, productId) == null) {
            out.put("canReview", false);
            out.put("reason", "NOT_PURCHASED");
            out.put("message", "Only customers who bought this product can review it. You can review once your order is delivered.");
            return out;
        }
        out.put("canReview", true);
        out.put("reason", null);
        out.put("message", null);
        return out;
    }

    @Transactional
    public ProductReviewResponse addReview(Long productId, Long userId, ProductReviewRequest request, List<MultipartFile> files) {
        ProductEntity product = productRepo.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (reviewRepo.existsByUserIdAndProductId(userId, productId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this product");
        }
        Long orderId = deliveredOrderId(userId, productId);
        if (orderId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only customers who bought this product can review it. You can review once your order is delivered.");
        }
        if (request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please give a rating from 1 to 5 stars");
        }
        String text = request.getReview() == null ? null : request.getReview().trim();
        if (text != null && text.length() > MAX_TEXT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review can be at most " + MAX_TEXT + " characters");
        }

        List<MultipartFile> uploads = files == null ? List.of() : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        checkFiles(uploads);
        List<ReviewMedia> media = new ArrayList<>();
        for (MultipartFile f : uploads) {
            boolean video = isVideo(f);
            String url = video ? cloudinary.uploadVideo(f, "reviews") : cloudinary.uploadFile(f, "reviews");
            media.add(new ReviewMedia(url, video ? "VIDEO" : "IMAGE"));
        }

        User user = userRepo.findById(userId).orElse(null);
        String name = user != null && user.getName() != null && !user.getName().isBlank()
                ? user.getName().trim()
                : (request.getUserName() != null && !request.getUserName().isBlank() ? request.getUserName().trim() : "Customer");

        ProductReview review = ProductReview.builder()
                .userId(userId)
                .userName(name)
                .userEmail(user != null ? user.getEmail() : request.getUserEmail())
                .product(product)
                .rating(request.getRating())
                .review(text == null || text.isEmpty() ? null : text)
                .imageUrl(media.stream().filter(m -> "IMAGE".equals(m.getMediaType())).map(ReviewMedia::getUrl).findFirst().orElse(null))
                .media(media)
                .orderId(orderId)
                .isVerified(true)
                .isVisible(true)
                .build();
        reviewRepo.save(review);
        updateRating(productId);
        return toResponse(review);
    }

    @Transactional(readOnly = true)
    public List<ProductReviewResponse> visibleReviews(Long productId) {
        return reviewRepo.findByProductIdAndIsVisibleTrue(productId).stream()
                .sorted(Comparator.comparing(ProductReview::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(ProductReviewService::toPublicResponse)
                .toList();
    }

    // ---------- staff ----------

    @Transactional(readOnly = true)
    public List<ProductReviewResponse> allReviews(Long productId) {
        List<ProductReview> list = productId != null ? reviewRepo.findByProductId(productId) : reviewRepo.findAll();
        return list.stream()
                .sorted(Comparator.comparing(ProductReview::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(ProductReviewService::toResponse)
                .toList();
    }

    /** Sets or changes the reply. A blank reply removes it. The customer gets a push when a reply is added. */
    @Transactional
    public ProductReviewResponse reply(Long reviewId, String reply) {
        ProductReview review = find(reviewId);
        String text = reply == null ? "" : reply.trim();
        if (text.length() > MAX_TEXT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reply can be at most " + MAX_TEXT + " characters");
        }
        boolean newReply = !text.isEmpty() && (review.getAdminReply() == null || review.getAdminReply().isBlank());
        review.setAdminReply(text.isEmpty() ? null : text);
        review.setAdminRepliedAt(text.isEmpty() ? null : LocalDateTime.now());
        reviewRepo.save(review);
        if (newReply) notifyReply(review);
        return toResponse(review);
    }

    @Transactional
    public ProductReviewResponse setVisible(Long reviewId, boolean visible) {
        ProductReview review = find(reviewId);
        review.setVisible(visible);
        reviewRepo.save(review);
        updateRating(review.getProduct().getId());
        return toResponse(review);
    }

    @Transactional
    public void delete(Long reviewId) {
        ProductReview review = find(reviewId);
        Long productId = review.getProduct().getId();
        reviewRepo.delete(review);
        reviewRepo.flush();
        updateRating(productId);
    }

    // ---------- helpers ----------

    private Long deliveredOrderId(Long userId, Long productId) {
        List<Object[]> rows = orderRepo.findOrdersWithProduct(userId, productId, OrderStatus.DELIVERED);
        return rows.isEmpty() ? null : (Long) rows.get(0)[0];
    }

    private ProductReview find(Long id) {
        return reviewRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
    }

    private void updateRating(Long productId) {
        Double avg = reviewRepo.getAverageRating(productId);
        Integer total = reviewRepo.getTotalReviews(productId);
        productRepo.updateRating(productId, avg != null ? avg : 0.0, total != null ? total : 0);
    }

    private static boolean isVideo(MultipartFile f) {
        String type = f.getContentType() == null ? "" : f.getContentType().toLowerCase(Locale.ROOT);
        return type.startsWith("video/");
    }

    private static void checkFiles(List<MultipartFile> files) {
        int photos = 0;
        int videos = 0;
        for (MultipartFile f : files) {
            String type = f.getContentType() == null ? "" : f.getContentType().toLowerCase(Locale.ROOT);
            if (type.startsWith("video/")) {
                videos++;
                if (f.getSize() > MAX_VIDEO_BYTES) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each video can be at most 50 MB");
                }
            } else if (type.startsWith("image/")) {
                photos++;
                if (f.getSize() > MAX_PHOTO_BYTES) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each photo can be at most 10 MB");
                }
            } else {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only photos and videos can be added to a review");
            }
        }
        if (photos > MAX_PHOTOS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can add up to " + MAX_PHOTOS + " photos");
        }
        if (videos > MAX_VIDEOS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can add up to " + MAX_VIDEOS + " videos");
        }
    }

    private void notifyReply(ProductReview review) {
        try {
            userRepo.findById(review.getUserId()).ifPresent(user -> {
                if (user.getPushToken() != null && !user.getPushToken().isBlank()) {
                    expoPushService.sendPushNotification(user.getPushToken(),
                            "Reply to your review",
                            "Vayuratha replied to your review of " + review.getProduct().getProductName(),
                            Map.of("type", "REVIEW_REPLY", "productId", review.getProduct().getId()));
                }
            });
        } catch (Exception e) {
            log.warn("Could not send review reply push for review {}: {}", review.getId(), e.getMessage());
        }
    }

    /** Open to everyone, without login: who wrote it is only a name. */
    private static ProductReviewResponse toPublicResponse(ProductReview r) {
        ProductReviewResponse response = toResponse(r);
        response.setUserId(null);
        response.setUserEmail(null);
        response.setOrderId(null);
        return response;
    }

    public static ProductReviewResponse toResponse(ProductReview r) {
        List<ReviewMedia> media = new ArrayList<>(r.getMedia() == null ? List.of() : r.getMedia());
        if (media.isEmpty() && r.getImageUrl() != null && !r.getImageUrl().isBlank()) {
            media.add(new ReviewMedia(r.getImageUrl(), "IMAGE")); // review written before multiple media
        }
        ProductEntity p = r.getProduct();
        return ProductReviewResponse.builder()
                .id(r.getId())
                .userId(r.getUserId())
                .userName(r.getUserName())
                .userEmail(r.getUserEmail())
                .rating(r.getRating())
                .review(r.getReview())
                .imageUrl(r.getImageUrl())
                .userProfileImage(r.getUserProfileImage())
                .adminReply(r.getAdminReply())
                .adminRepliedAt(r.getAdminRepliedAt())
                .isVerified(r.isVerified())
                .isVisible(r.isVisible())
                .createdAt(r.getCreatedAt())
                .productId(p != null ? p.getId() : null)
                .productName(p != null ? p.getProductName() : null)
                .productImage(p != null ? p.getMainImage() : null)
                .media(media)
                .orderId(r.getOrderId())
                .build();
    }
}
