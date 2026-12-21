package com.vayurathaEcom.vayuecom.controller;

import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import com.vayurathaEcom.vayuecom.security.AccessGuard;
import com.vayurathaEcom.vayuecom.service.InvoiceService;
import com.vayurathaEcom.vayuecom.service.ProductService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Slf4j
@SecurityRequirement(name = "bearerAuth")
public class ProductController {
    private final ProductService productService;
    private final FileExportImportService fileService;
    private final ObjectMapper objectMapper;
    private final InvoiceService invoiceService;
    private final AccessGuard accessGuard;
    private final com.vayurathaEcom.vayuecom.service.products.OrderRefundService orderRefundService;
    private final com.vayurathaEcom.vayuecom.service.products.ProductReviewService reviewService;
    private final com.vayurathaEcom.vayuecom.service.products.OrderShipmentService shipmentService;
    private final com.vayurathaEcom.vayuecom.service.products.ProductPurgeService purgeService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> create(
            @RequestPart("data") String dataJson,
            @RequestPart(value = "mainImage",
                    required = false)
            MultipartFile mainImage,
            @RequestPart(value = "images",
                    required = false)
            List<MultipartFile> images,
            @RequestPart(value = "video", required = false)
            MultipartFile video) {

        ProductRequestDTO dto = parse(dataJson, ProductRequestDTO.class);
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(dto, mainImage, images, video));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>> update(
            @PathVariable Long id,
            @RequestPart("data") String dataJson,
            @RequestPart(value = "mainImage",required = false)
            MultipartFile mainImage,
            @RequestPart(value = "images",required = false)
            List<MultipartFile> images,
            @RequestPart(value = "video",required = false)
            MultipartFile video
    ) {

        ProductRequestDTO dto = parse(
                dataJson, ProductRequestDTO.class
        );
        return ResponseEntity.ok(productService.updateProduct(id, dto, mainImage, images, video));
    }

    // ── DELETE ──
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>>
    delete(@PathVariable Long id) {
        return ResponseEntity.ok(productService.deleteProduct(id));
    }

    @GetMapping
    public ResponseEntity<ApiResponseDto<?>> getAll(@RequestParam(required = false) Long userId) {
        return ResponseEntity.ok(productService.getAllProducts(userId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<?>> getById(
            @PathVariable Long id,
            @RequestParam(required = false)
            Long userId
    ) {
        return ResponseEntity.ok(productService.getProductById(id, userId));
    }

    // ── UPDATE STOCK ──
    @PatchMapping("/{id}/stock")
    public ResponseEntity<ApiResponseDto<?>> updateStock(
            @PathVariable Long id,
            @Valid @RequestBody
            UpdateStockRequest request
    ) {
        return ResponseEntity.ok(productService.updateStock(id, request));
    }

    // ── ADD REVIEW ──
    @PostMapping(value = "/{productId}/reviews", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponseDto<?>>
    addReview(
            @PathVariable Long productId,
            @RequestPart("data") String dataJson,
            @RequestPart(value = "media", required = false)
            List<MultipartFile> media,
            @RequestPart(value = "image", required = false)
            MultipartFile image)
    {
        ProductReviewRequest request = parse(dataJson, ProductReviewRequest.class);
        Long userId = accessGuard.requireMobileUserId();
        List<MultipartFile> files = new java.util.ArrayList<>();
        if (media != null) files.addAll(media);
        if (image != null) files.add(image); // older app versions send one photo as "image"
        var review = reviewService.addReview(productId, userId, request, files);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDto.builder().success(true).statusCode(201)
                        .message("Review added successfully").data(review).build());
    }

    // ── CAN THIS CUSTOMER REVIEW? (only after a delivered order) ──
    @GetMapping("/{productId}/reviews/eligibility")
    public ResponseEntity<ApiResponseDto<?>> reviewEligibility(@PathVariable Long productId) {
        Long userId = accessGuard.isMobileUser() ? accessGuard.mobileUserId() : null;
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200)
                .message("Review eligibility").data(reviewService.eligibility(productId, userId)).build());
    }

    // ── ADMIN EDIT REVIEW ──
    @PatchMapping("/reviews/{reviewId}")
    public ResponseEntity<ApiResponseDto<?>>
    editReview(
            @PathVariable Long reviewId,
            @RequestBody
            AdminReviewEditRequest request
    ) {
        return ResponseEntity.ok(
                productService.editReview(
                        reviewId, request));
    }

    // ── GET REVIEWS ──
    @GetMapping("/{productId}/reviews")
    public ResponseEntity<ApiResponseDto<?>>
    getReviews(
            @PathVariable Long productId) {
        var list = reviewService.visibleReviews(productId);
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200)
                .message("Reviews: " + list.size()).data(list).build());
    }

    // ── DELETE REVIEW ──
    @DeleteMapping("/reviews/{reviewId}")
    public ResponseEntity<ApiResponseDto<?>>
    deleteReview(
            @PathVariable Long reviewId) {
        return ResponseEntity.ok(
                productService.deleteReview(reviewId));
    }

    // ── PLACE ORDER ──
    @PostMapping("/orders")
    public ResponseEntity<ApiResponseDto<?>> placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
        request.setUserId(accessGuard.requireMobileUserId());
        ApiResponseDto<?> response = productService.placeOrder(request);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    // ── USER ORDERS ──
    @GetMapping("/orders/user/{userId}")
    public ResponseEntity<ApiResponseDto<?>> getUserOrders(
            @PathVariable Long userId) {
        return ResponseEntity.ok(productService.getUserOrders(userId));
    }

    // ── ORDER BY ID ──
    @GetMapping("/orders/{orderId}")
    public ResponseEntity<ApiResponseDto<?>> getOrderById(@PathVariable Long orderId) {
        accessGuard.requireOrderAccess(orderId);
        return ResponseEntity.ok(productService.getOrderById(orderId));
    }

    // ── ALL ORDERS (Admin) ──
    @GetMapping("/orders")
    public ResponseEntity<ApiResponseDto<?>>
    getAllOrders() {
        return ResponseEntity.ok(productService.getAllOrders());
    }


    @PatchMapping("/orders/{orderId}/status")
    public ResponseEntity<ApiResponseDto<?>>
    updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody
            UpdateOrderStatusRequest request
    ) {
        return ResponseEntity.ok(productService.updateOrderStatus(orderId, request));
    }

    /** Staff: try a failed refund of a cancelled order again. */
    @PostMapping("/orders/{orderId}/refund-retry")
    public ResponseEntity<ApiResponseDto<?>> retryRefund(@PathVariable Long orderId) {
        orderRefundService.retry(orderId);
        return ResponseEntity.ok(productService.getOrderById(orderId));
    }

    // ── ORDER TRACKING ──
    @GetMapping("/orders/{orderId}/tracking")
    public ResponseEntity<ApiResponseDto<?>> getTracking(@PathVariable Long orderId) {
        accessGuard.requireOrderAccess(orderId);
        return ResponseEntity.ok(productService.getOrderTracking(orderId));
    }

    // ── SHIPMENT: courier + tracking ID (staff) ──
    @PutMapping("/orders/{orderId}/shipment")
    public ResponseEntity<ApiResponseDto<?>> updateShipment(
            @PathVariable Long orderId,
            @RequestBody com.vayurathaEcom.vayuecom.service.products.OrderShipmentService.ShipmentRequest request) {
        shipmentService.update(orderId, request);
        return ResponseEntity.ok(productService.getOrderById(orderId));
    }

    @DeleteMapping("/orders/{orderId}/shipment")
    public ResponseEntity<ApiResponseDto<?>> clearShipment(@PathVariable Long orderId) {
        shipmentService.clear(orderId);
        return ResponseEntity.ok(productService.getOrderById(orderId));
    }

    // ── EXPORT BUYERS (Admin) ──
    @GetMapping("/orders/export/buyers")
    public ResponseEntity<byte[]> exportBuyers(@RequestParam ExportType exportType) {
        var data = productService.exportBuyers(exportType);
        return buildExportResponse(data, exportType, "buyers_report");
    }

    // ── EXPORT ORDERS (Admin) ──
    @GetMapping("/orders/export/orders")
    public ResponseEntity<byte[]> exportOrders(@RequestParam ExportType exportType) {
        var data = productService.exportOrders(exportType);
        return buildExportResponse(data, exportType, "orders_report");
    }

    @GetMapping("/new-arrivals")
    public ResponseEntity<ApiResponseDto<?>> getNewArrivals(@RequestParam(required = false) Long userId) {
        return ResponseEntity.ok(productService.getNewArrivals(userId));
    }

    @PatchMapping("/{id}/new-arrival")
    public ResponseEntity<ApiResponseDto<?>> markNewArrival(@PathVariable Long id,
                                                            @RequestParam(defaultValue = "30")
                                                            Integer days
    ) {
        return ResponseEntity.ok(productService.markAsNewArrival(id, days));
    }

    @DeleteMapping("/{id}/new-arrival")
    public ResponseEntity<ApiResponseDto<?>> removeNewArrival(@PathVariable Long id) {
        return ResponseEntity.ok(productService.removeFromNewArrival(id));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponseDto<?>> getStats() {
        return ResponseEntity.ok(productService.getProductStats());
    }

    @GetMapping("/archived")
    public ResponseEntity<ApiResponseDto<?>> getArchived() {
        return ResponseEntity.ok(productService.getArchivedProducts());
    }

    /** Staff: delete an archived product for good. Needs PRODUCT_DELETE (DELETE /api/v1/products/** rule). */
    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<ApiResponseDto<?>> deletePermanently(@PathVariable Long id) {
        String name = purgeService.deleteForever(id);
        return ResponseEntity.ok(ApiResponseDto.builder().success(true).statusCode(200)
                .message("'" + name + "' deleted permanently").build());
    }

    @PatchMapping("/{id}/restore")
    public ResponseEntity<ApiResponseDto<?>> restore(@PathVariable Long id) {
        return ResponseEntity.ok(productService.restoreProduct(id));
    }

    @PatchMapping("/orders/{orderId}/cancel")
    public ResponseEntity<ApiResponseDto<?>> cancelOrder(
            @PathVariable Long orderId,
            @RequestBody java.util.Map<String, Object> body) {
        Long userId = accessGuard.requireMobileUserId();
        String reason = (String) body.get("reason");
        ApiResponseDto<?> response = productService.cancelOrder(orderId, userId, reason);
        return ResponseEntity.status(response.getStatusCode()).body(response);
    }

    @PostMapping("/orders/import")
    public ResponseEntity<ApiResponseDto<?>> importOrders(@RequestParam("file") MultipartFile file) {
        var result = productService.importOrders(file);
        return ResponseEntity.ok(ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message(result.getSuccessItems().size() + " orders imported, " + result.getErrors().size() + " failed")
                .data(result)
                .build());
    }

    @GetMapping("/orders/{orderId}/invoice")
    public ResponseEntity<byte[]> downloadInvoice(@PathVariable String orderId) {
        accessGuard.requireOrderAccess(orderId);
        byte[] pdfBytes = invoiceService.generateOrderInvoice(orderId);
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=invoice_" + orderId + ".pdf");
        headers.add(HttpHeaders.CONTENT_TYPE, "application/pdf");
        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }
    @PostMapping("/orders/{orderId}/invoice/email")
    public ResponseEntity<ApiResponseDto<?>> emailInvoice(@PathVariable String orderId) {
        accessGuard.requireOrderAccess(orderId);
        invoiceService.emailInvoice(orderId);
        return ResponseEntity.ok(ApiResponseDto.builder()
                .success(true).statusCode(200)
                .message("Invoice sent to your email successfully")
                .build());
    }

    // ── Helpers ──
    private ResponseEntity<byte[]> buildExportResponse(
            java.io.ByteArrayInputStream data,
            ExportType exportType,
            String baseName
    ) {
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=" +
                        fileService.getFilename(
                                exportType, baseName));
        headers.add(HttpHeaders.CONTENT_TYPE,
                fileService.getContentType(exportType));
        try {
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(data.readAllBytes());

        } catch (Exception e) {
            throw new RuntimeException("Export failed");
        }
    }

    private <T> T parse(String json, Class<T> clazz) {
        try {
            return objectMapper.readValue(json, clazz);
        } catch (Exception e) {
            throw new RuntimeException("Some details are not valid. Please check the form and try again", e);
        }
    }
}
