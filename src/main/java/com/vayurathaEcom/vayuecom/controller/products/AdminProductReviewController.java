package com.vayurathaEcom.vayuecom.controller.products;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.service.products.ProductReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Staff: see every product review, reply to it, hide it or delete it. */
@RestController
@RequestMapping("/api/v1/admin/product-reviews")
@RequiredArgsConstructor
public class AdminProductReviewController {

    private final ProductReviewService reviewService;

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> list(@RequestParam(required = false) Long productId) {
        var list = reviewService.allReviews(productId);
        return ok("Reviews: " + list.size(), list);
    }

    @PutMapping("/{id}/reply")
    public ResponseEntity<ApiResponseDto<?>> reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ok("Reply saved", reviewService.reply(id, body == null ? null : body.get("reply")));
    }

    @PatchMapping("/{id}/visibility")
    public ResponseEntity<ApiResponseDto<?>> visibility(@PathVariable Long id, @RequestParam boolean visible) {
        return ok(visible ? "Review shown" : "Review hidden", reviewService.setVisible(id, visible));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> delete(@PathVariable Long id) {
        reviewService.delete(id);
        return ok("Review deleted", null);
    }

    private static ResponseEntity<ApiResponseDto<?>> ok(String msg, Object data) {
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200).message(msg).data(data).build());
    }
}
