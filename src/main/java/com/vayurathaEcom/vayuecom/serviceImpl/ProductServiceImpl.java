package com.vayurathaEcom.vayuecom.serviceImpl;

import com.cloudinary.Api;
import com.vayurathaEcom.vayuecom.DTO.request.*;
import com.vayurathaEcom.vayuecom.DTO.response.*;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.enitity.*;
import com.vayurathaEcom.vayuecom.enums.*;
import com.vayurathaEcom.vayuecom.repository.*;
import com.vayurathaEcom.vayuecom.service.CloudinaryService;
import com.vayurathaEcom.vayuecom.service.EmailService;
import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import com.vayurathaEcom.vayuecom.service.InvoiceService;
import com.vayurathaEcom.vayuecom.service.ProductService;

import com.vayurathaEcom.vayuecom.service.products.ProductCategoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepo;

    @org.springframework.beans.factory.annotation.Value("${order.shipping.fee:40}")
    private BigDecimal shippingFee;

    @org.springframework.beans.factory.annotation.Value("${order.shipping.free-above:500}")
    private BigDecimal shippingFreeAbove;
    private final ProductReviewRepository reviewRepo;
    private final OrderRepository orderRepo;
    private final OrderTrackingRepository trackingRepo;
    private final WishlistRepository wishlistRepo;
    private final CartRepository cartRepo;
    private final CloudinaryService cloudinary;
    private final CloudinaryServiceImpl cloudinaryImpl;
    private final FileExportImportService fileService;
    private final UserAddressRepository addressRepo;
    private final EmailService emailService;
    private final InvoiceService invoiceService;
    private final ExpoPushService expoPushService;
    private final com.vayurathaEcom.vayuecom.repository.UserRepository userRepository;
    private final com.vayurathaEcom.vayuecom.component.imports.GenericImporter genericImporter;
    private final OdooStockPushService odooStockPushService;
    private final com.vayurathaEcom.vayuecom.service.PaymentProofService paymentProofService;
    private final com.vayurathaEcom.vayuecom.service.mobiletest.ScoreCouponServiceImpl scoreCouponService;
    private final com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService promoCoupons;
    private final ProjectRepository projectRepo;
    private final OdooProductStatusService odooProductStatusService;
    private static final String FOLDER = "products";
    private final ProductCategoryService productCategoryService;
    private final PlatformTransactionManager transactionManager;
    private final com.vayurathaEcom.vayuecom.service.products.OrderRefundService orderRefundService;
    private final com.vayurathaEcom.vayuecom.repository.ArchivedRecordRepository archivedRecordRepository;


    @Override
    @Transactional
    public ApiResponseDto<?> createProduct(ProductRequestDTO dto, MultipartFile mainImage, List<MultipartFile> images, MultipartFile video) {
        if (productRepo.existsByProductName(
                dto.getProductName())) {
            return error(409,
                    "Product name already exists");
        }
        dto.setCategory(productCategoryService.requireCode(dto.getCategory()));

        // First, so a rejected video leaves no images behind
        String videoUrl = hasFile(video) ? cloudinary.uploadVideo(video, FOLDER) : null;

        String mainImageUrl = null;
        if (mainImage != null &&
                !mainImage.isEmpty()) {
            mainImageUrl = cloudinary
                    .uploadFile(mainImage, FOLDER);
        }

        List<String> imageUrls =(images != null && !images.isEmpty())
                        ? cloudinary.uploadFiles(
                        images, FOLDER)
                        : List.of();

        long count = productRepo.count() + 1;
        String productId = String.format(
                "PRD%04d", count);

        LocalDateTime now = LocalDateTime.now();
        int newArrivalDays =dto.getNewArrivalDays() != null
                        ? dto.getNewArrivalDays() : 30;

        LocalDateTime newArrivalUntil = null;
        if (dto.isNewArrival()) {
            newArrivalUntil = now.plusDays(
                    newArrivalDays);
        }

        ProductEntity product =ProductEntity.builder()
                        .productId(productId)
                        .productName(dto.getProductName())
                        .description(dto.getDescription())
                        .price(dto.getPrice())
                        .discountPrice(dto.getDiscountPrice())
                        .stock(dto.getStock())
                        .category(dto.getCategory())
                        .brand(dto.getBrand())
                        .mainImage(mainImageUrl)
                        .images(imageUrls)
                        .videoUrl(videoUrl)
                        .highlights(dto.getHighlights())
                        .specifications(
                                dto.getSpecifications())
                        .isFeatured(dto.isFeatured())
                        .isActive(true)
                        .isNewArrival(dto.isNewArrival())
                        .arrivedAt(dto.isNewArrival() ? now : null)
                        .newArrivalUntil(newArrivalUntil)
                        .build();

        ProductEntity saved =
                productRepo.save(product);

        log.info("Product created: {} | NewArrival: {}",
                productId, dto.isNewArrival());

        return success(201,
                "Product created successfully" +
                        (dto.isNewArrival()
                                ? " and added to New Arrivals!"
                                : ""),
                toProductResponse(saved, null));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateProduct(Long id, ProductRequestDTO dto, MultipartFile mainImage, List<MultipartFile> images, MultipartFile video) {
        ProductEntity product =productRepo.findById(id).orElse(null);
        if (product == null) {
            return error(404, "Product not found");
        }

        // First, so a rejected video changes nothing else
        String oldVideo = product.getVideoUrl();
        if (hasFile(video)) {
            product.setVideoUrl(cloudinary.uploadVideo(video, FOLDER));
        } else if (Boolean.TRUE.equals(dto.getRemoveVideo())) {
            product.setVideoUrl(null);
        }

        String oldMain = product.getMainImage();
        List<String> oldImages = product.getImages() == null ? List.of() : List.copyOf(product.getImages());
        if (hasFile(mainImage)) {
            product.setMainImage(cloudinary.uploadFile(mainImage, FOLDER));
        }

        List<MultipartFile> newImages = images == null ? List.of() : images.stream().filter(ProductServiceImpl::hasFile).toList();
        List<String> removeImages = dto.getRemoveImages();
        if (!newImages.isEmpty() || (removeImages != null && !removeImages.isEmpty())) {
            List<String> kept = new ArrayList<>();
            if (removeImages != null) {
                oldImages.stream().filter(url -> !removeImages.contains(url)).forEach(kept::add);
            }
            // One by one, so a failed upload stops the save instead of losing that image silently
            for (MultipartFile image : newImages) kept.add(cloudinary.uploadFile(image, FOLDER));
            product.setImages(kept);
        }

        product.setProductName(dto.getProductName());
        product.setDescription(dto.getDescription());
        product.setPrice(dto.getPrice());
        product.setDiscountPrice(
                dto.getDiscountPrice());
        product.setStock(dto.getStock());
        product.setCategory(productCategoryService.requireCode(dto.getCategory()));
        product.setBrand(dto.getBrand());
        product.setHighlights(dto.getHighlights());
        product.setSpecifications(
                dto.getSpecifications());
        product.setFeatured(dto.isFeatured());

        ProductEntity updated =
                productRepo.saveAndFlush(product);

        if (oldVideo != null && !oldVideo.equals(updated.getVideoUrl())) {
            cloudinary.deleteVideo(oldVideo);
        }
        deleteUnusedImages(oldMain, oldImages, updated);

        return success(200,
                "Product updated successfully",
                toProductResponse(updated, null));
    }

    /** Deletes the image files this product no longer uses, only once the change is saved. */
    private void deleteUnusedImages(String oldMain, List<String> oldImages, ProductEntity product) {
        List<String> inUse = new ArrayList<>(product.getImages() == null ? List.of() : product.getImages());
        inUse.add(product.getMainImage());
        List<String> unused = java.util.stream.Stream.concat(java.util.stream.Stream.of(oldMain == null ? "" : oldMain), oldImages.stream())
                .filter(url -> !inUse.contains(url))
                .map(cloudinaryImpl::extractPublicId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (unused.isEmpty()) return;
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            cloudinary.deleteFiles(unused);
                        } catch (Exception e) {
                            log.warn("Product saved, but some old images are still in Cloudinary: {}", e.getMessage());
                        }
                    }
                });
    }

    @Override
    @Transactional
    public ApiResponseDto<?> deleteProduct(Long id) {
        ProductEntity product = productRepo.findById(id).orElse(null);
        if (product == null) {
            return error(404, "Product not found");
        }
        product.setActive(false);
        productRepo.save(product);
        odooProductStatusService.archiveInOdoo(product.getOdooProductId());
        return success(200, "Product '" + product.getProductName() + "' deactivated", null);
    }

    @Override
    @Transactional
    public ApiResponseDto<?> getAllProducts(Long userId) {
        List<ProductEntity> products =
                productRepo.findAll().stream()
                        .sorted(java.util.Comparator.comparing(ProductEntity::getId))
                        .filter(ProductEntity::isActive)
                        .toList();

        if (products.isEmpty()) {
            return error(404, "No products found");
        }

        return success(200,
                "Products: " + products.size(),
                products.stream()
                        .map(p -> toProductResponse(
                                p, userId))
                        .toList());
    }

    @Override
    @Transactional
    public ApiResponseDto<?> getProductById(Long id, Long userId) {
        ProductEntity product =
                productRepo.findById(id).orElse(null);

        if (product == null) {
            return error(404, "Product not found");
        }

        return success(200,
                "Product found",
                toProductResponse(product, userId));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateStock(Long id, UpdateStockRequest request) {
        ProductEntity product = productRepo.findById(id).orElse(null);
        if (product == null) {
            return error(404, "Product not found");
        }

        int oldStock = product.getStock();
        productRepo.updateStock(id, request.getStock());

        product.setStock(request.getStock());

        log.info("Stock updated: {} {} → {}",
                product.getProductId(),
                oldStock, request.getStock());

        return success(200,
                "Stock updated: " + oldStock +
                        " → " + request.getStock(),
                java.util.Map.of(
                        "productId", product.getProductId(),
                        "productName", product.getProductName(),
                        "previousStock", oldStock,
                        "currentStock", request.getStock(),
                        "inStock", request.getStock() > 0
                ));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> addReview(Long productId, ProductReviewRequest request, MultipartFile image) {
        ProductEntity product =
                productRepo.findById(productId)
                        .orElse(null);

        if (product == null) {
            return error(404, "Product not found");
        }

        if (reviewRepo.existsByUserIdAndProductId(
                request.getUserId(), productId)) {
            return error(409,
                    "You already reviewed this product");
        }

        String imageUrl = null;
        if (image != null && !image.isEmpty()) {
            imageUrl = cloudinary.uploadFile(image, "reviews");
        }

        ProductReview review =
                ProductReview.builder()
                        .userId(request.getUserId())
                        .userName(request.getUserName())
                        .userEmail(request.getUserEmail())
                        .product(product)
                        .rating(request.getRating())
                        .review(request.getReview())
                        .imageUrl(imageUrl)
                        .isVerified(false)
                        .isVisible(true)
                        .build();

        reviewRepo.save(review);

        // Update product rating
        updateProductRating(productId);

        return success(201,
                "Review added successfully",
                toReviewResponse(review));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> editReview(Long reviewId, AdminReviewEditRequest request) {
        ProductReview review =
                reviewRepo.findById(reviewId)
                        .orElse(null);

        if (review == null) {
            return error(404, "Review not found");
        }

        if (request.getReview() != null) {
            review.setReview(request.getReview());
        }
        if (request.getAdminReply() != null) {
            review.setAdminReply(
                    request.getAdminReply());
        }
        if (request.getIsVisible() != null) {
            review.setVisible(
                    request.getIsVisible());
        }
        if (request.getIsVerified() != null) {
            review.setVerified(
                    request.getIsVerified());
        }

        reviewRepo.save(review);

        // Update product rating if visibility changed
        updateProductRating(
                review.getProduct().getId());

        return success(200,
                "Review updated successfully",
                toReviewResponse(review));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> getProductReviews(Long productId) {
        List<ProductReview> reviews =
                reviewRepo
                        .findByProductIdAndIsVisibleTrue(
                                productId);

        return success(200,
                "Reviews: " + reviews.size(),
                reviews.stream()
                        .map(this::toReviewResponse)
                        .toList());
    }

    @Override
    public ApiResponseDto<?> deleteReview(Long reviewId) {
        ProductReview review =
                reviewRepo.findById(reviewId)
                        .orElse(null);

        if (review == null) {
            return error(404, "Review not found");
        }

        Long productId = review.getProduct().getId();
        reviewRepo.delete(review);
        updateProductRating(productId);

        return success(200,
                "Review deleted", null);
    }

    @Override
    public ApiResponseDto<?> placeOrder(PlaceOrderRequest request) {
        List<OrderItemValidated> validatedItems =
                new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        String address;
        String city;
        String state;
        String postalCode;
        String customerName;
        String customerMobile;

        if (request.getAddressId() != null) {
            // to use saved address
            AddressEntity savedAddress =addressRepo.findByIdAndUserId(request.getAddressId(), request.getUserId()).orElse(null);
            if (savedAddress == null) {
                return error(404,"Selected address not found. " +"Please choose another address");
            }
            address = savedAddress.getAddress();
            city = savedAddress.getCity();
            state = savedAddress.getState();
            postalCode = savedAddress.getPostalCode();
            customerName = savedAddress.getFullName();
            customerMobile = savedAddress.getMobile();

        } else {
            //to use the Manual address
            if (request.getAddress() == null || request.getAddress().isBlank()) {
                return error(400, "Please select a saved address " + "or enter address manually");}
            address = request.getAddress();
            city = request.getCity();
            state = request.getState();
            postalCode = request.getPostalCode();
            customerName = request.getCustomerName();
            customerMobile =
                    request.getCustomerMobile();
        }


        for (var itemReq : request.getItems()) {
            ProductEntity product = productRepo.findById(itemReq.getProductId()).orElse(null);
            if (product == null) {
                return error(404, "Product not found: ID " + itemReq.getProductId());
            }

            if (!product.isActive()) {
                return error(400, "Product '" + product.getProductName() + "' is not available");
            }

            if (product.getStock() < itemReq.getQuantity()) {
                return error(400,"Insufficient stock for '" +
                        product.getProductName() +
                        "'. Available: " +
                        product.getStock() +
                        ", Requested: " +
                        itemReq.getQuantity());
            }

            BigDecimal price =product.getDiscountPrice() != null
                    ? product.getDiscountPrice()
                    : product.getPrice();

            BigDecimal itemTotal = price.multiply(BigDecimal.valueOf(
                    itemReq.getQuantity()));

            total = total.add(itemTotal);

            validatedItems.add(new OrderItemValidated(product, itemReq.getQuantity(),price, itemTotal));
        }
        PaymentStatus paymentStatus;
        OrderStatus orderStatus;
        String trackingDesc;
        TrackingStatus trackingStatus;

        // A coupon code staff added in the dashboard
        com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.Quote promo = null;
        if (promoCoupons.usesPromo(request.getUserId(), request.getCouponCode(),
                com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.PRODUCT)) {
            try {
                promo = promoCoupons.quote(request.getUserId(), request.getCouponCode(),
                        com.vayurathaEcom.vayuecom.service.coupon.PromoCouponService.PRODUCT, total);
            } catch (org.springframework.web.server.ResponseStatusException ex) {
                return error(ex.getStatusCode().value(), ex.getReason() != null ? ex.getReason() : "Invalid coupon");
            }
        }

        // Delivery charge: added after the coupon (a coupon only lowers the price of the items).
        // The app shows the same rule, so what the customer sees is what is charged and saved.
        BigDecimal shippingFee = shippingFor(total);

        // Products are paid online only: cash on delivery is switched off
        if (request.getPaymentType() == null || request.getPaymentType() == PaymentType.CASH_ON_DELIVERY) {
            return error(400, "Cash on delivery is not available. Please pay online");
        }
        if (request.getPaymentId() == null ||request.getPaymentId().isBlank()) {
            return error(400,"Payment ID is required for " +request.getPaymentType() +" payment");
        }
        // the order keeps what was really charged: items after the coupon, plus delivery
        total = (promo != null ? promo.finalAmount() : afterCoupon(total, request.getUserId(), request.getCouponCode()))
                .add(shippingFee);
        paymentProofService.requirePaid(request.getPaymentId(), total, "PRODUCT_");
        paymentStatus = PaymentStatus.SUCCESS;
        orderStatus = OrderStatus.CONFIRMED;
        trackingDesc ="Payment received via " +request.getPaymentType().name().replace("_", " ") +". Order confirmed!";
        trackingStatus =TrackingStatus.PAYMENT_CONFIRMED;

        // Stock, order and tracking are saved together: if any item has run out, nothing is saved
        BigDecimal orderTotal = total;
        java.util.concurrent.atomic.AtomicReference<OrderItemValidated> soldOut = new java.util.concurrent.atomic.AtomicReference<>();
        Order savedOrder = new TransactionTemplate(transactionManager).execute(tx -> {
            // Always in product id order, so two orders with the same products can't block each other
            for (var v : validatedItems.stream()
                    .sorted(java.util.Comparator.comparing((OrderItemValidated i) -> i.product().getId()))
                    .toList()) {
                if (productRepo.incrementSoldAndDecrementStock(v.product().getId(), v.quantity()) == 0) {
                    soldOut.set(v);
                    tx.setRollbackOnly();
                    return null;
                }
            }

            orderRepo.lockOrderNumber();
            Order order = orderRepo.save(Order.builder()
                    .orderId(generateOrderId(java.util.Set.of()))
                    .userId(request.getUserId())
                    .customerName(customerName)
                    .customerEmail(request.getCustomerEmail())
                    .customerMobile(customerMobile)
                    .address(address)
                    .city(city)
                    .state(state)
                    .postalCode(postalCode)
                    .totalAmount(orderTotal)
                    .shippingFee(shippingFee)
                    .paymentType(request.getPaymentType())
                    .paymentId(request.getPaymentId())
                    .paymentReference(
                            request.getPaymentReference())
                    .paymentStatus(paymentStatus)
                    .orderStatus(orderStatus)
                    .specialInstructions(
                            request.getSpecialInstructions())
                    .build());

            List<OrderItem> orderItems = new ArrayList<>();
            for (var v : validatedItems) {
                orderItems.add(OrderItem.builder()
                        .order(order)
                        .product(v.product())
                        .quantity(v.quantity())
                        .unitPrice(v.unitPrice())
                        .totalPrice(v.totalPrice())
                        .build());
            }
            order.setItems(orderItems);
            Order saved = orderRepo.save(order);

            addTracking(saved,
                    TrackingStatus.ORDER_PLACED,
                    "Order placed successfully",
                    request.getCity());

            addTracking(saved,
                    trackingStatus,
                    trackingDesc,
                    request.getCity());
            return saved;
        });

        if (savedOrder == null) {
            String name = soldOut.get().product().getProductName();
            if (request.getPaymentType() == PaymentType.CASH_ON_DELIVERY) {
                return error(409, "Sorry, '" + name + "' just went out of stock. Please update your cart");
            }
            log.error("Paid but out of stock, refund needed: user={} payment={} product={}",
                    request.getUserId(), request.getPaymentId(), name);
            return error(409, "Sorry, '" + name + "' just went out of stock, so your order was not placed. " +
                    "Please do not pay again. Contact support for a refund with payment ID " + request.getPaymentId());
        }
        String orderId = savedOrder.getOrderId();
        if (promo != null) {
            promoCoupons.recordUsed(promo, request.getUserId(), orderId, request.getPaymentId());
        }

        // The order is saved now, so a slow or failed message can't affect it
        userRepository.findById(request.getUserId()).ifPresent(user -> {
            if (user.getPushToken() != null && !user.getPushToken().isBlank()) {

                expoPushService.sendPushNotification(
                        user.getPushToken(),
                        "Order Confirmed",
                        "Your order " + savedOrder.getOrderId() + " has been confirmed.",
                        java.util.Map.of(
                                "type", "ORDER",
                                "target", "TrackOrders",
                                "orderId", savedOrder.getOrderId()
                        )
                );
            }
        });

        try {
            invoiceService.emailInvoice(savedOrder.getOrderId());
        } catch (Exception e) {
            log.error("Failed to send order confirmation with invoice: {}", e.getMessage());
        }

        for (var v : validatedItems) {
            // Reduce the same quantity in Odoo (never breaks the order flow if Odoo is down)
            odooStockPushService.adjustStock(
                    v.product().getId(),
                    -v.quantity());

            log.info("Stock deducted: {} qty={}",
                    v.product().getProductId(),
                    v.quantity());
        }

        log.info("Order created: {} | Payment: {} | {}",
                orderId,
                request.getPaymentType(),
                paymentStatus);
        return success(201,
                buildSuccessMessage(
                        request.getPaymentType(),
                        orderId, total),
                toOrderResponse(savedOrder));

    }

    @Override
    public ApiResponseDto<?> getUserOrders(Long userId) {
        List<Order> orders =orderRepo.findByUserIdOrderByOrderedAtDesc(userId);
        if (orders.isEmpty()) {
            return success(200,
                    "No orders found", List.of());
        }

        return success(200,
                "Orders: " + orders.size(),
                orders.stream()
                        .map(this::toOrderResponse)
                        .toList());
    }

    @Override
    public ApiResponseDto<?> getOrderById(Long orderId) {
        Order order = orderRepo
                .findById(orderId).orElse(null);

        if (order == null) {
            return error(404, "Order not found");
        }

        return success(200,
                "Order found",
                toOrderResponse(order));
    }

    @Override
    public ApiResponseDto<?> getAllOrders() {
        List<Order> orders = orderRepo.findAll().stream()
                .sorted(java.util.Comparator.comparing(Order::getId))
                .toList();
        return success(200,
                "Total orders: " + orders.size(),
                orders.stream()
                        .map(this::toOrderResponse)
                        .toList());
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateOrderStatus(Long orderId, UpdateOrderStatusRequest request) {
        Order order = orderRepo.findByIdForUpdate(orderId).orElse(null);
        if (order == null) {
            return error(404, "Order not found");
        }
        OrderStatus old = order.getOrderStatus();
        if (com.vayurathaEcom.vayuecom.service.products.OrderRefundService.started(order)
                && request.getOrderStatus() != OrderStatus.CANCELLED && request.getOrderStatus() != OrderStatus.REFUNDED) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                    "The refund for this order has started, so it can't be opened again");
        }
        com.vayurathaEcom.vayuecom.util.StatusRules.check(com.vayurathaEcom.vayuecom.util.StatusRules.ORDER, old, request.getOrderStatus());
        order.setOrderStatus(request.getOrderStatus());
        orderRepo.save(order);

        // Admin cancelled the order: give the stock back (here and in Odoo)
        if (request.getOrderStatus() == OrderStatus.CANCELLED && old != OrderStatus.CANCELLED) {
            restoreStockForOrder(order);
            // REFUNDED means staff already paid it back by hand: never pay twice
            if (old != OrderStatus.REFUNDED) orderRefundService.onCancelled(order);
        }

        TrackingStatus trackingStatus = request.getTrackingStatus() != null
                ? request.getTrackingStatus()
                : mapOrderStatusToTrackingStatus(request.getOrderStatus());

        if (trackingStatus != null) {
            String description = request.getTrackingDescription() != null
                    ? request.getTrackingDescription()
                    : "Order status updated to " +
                    request.getOrderStatus().name().replace("_", " ");
            String location = request.getTrackingLocation() != null
                    ? request.getTrackingLocation()
                    : order.getCity();

            addTracking(order, trackingStatus, description, location);
        }

        if (old != request.getOrderStatus() && order.getUserId() != null) {
            userRepository.findById(order.getUserId()).ifPresent(user -> {
                if (user.getPushToken() != null && !user.getPushToken().isBlank()) {
                    expoPushService.sendPushNotification(
                            user.getPushToken(),
                            "Order Update",
                            "Your order " + order.getOrderId() + " is now " +
                                    request.getOrderStatus().name().replace("_", " "),
                            java.util.Map.of("orderId", order.getOrderId(), "type", "ORDER_STATUS", "target", "TrackOrders")
                    );
                }
            });
        }

        try {
            emailService.sendEmail(
                    order.getCustomerEmail(),
                    "Order Update — " + order.getOrderId(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.statusUpdate(order.getCustomerName(), order.getOrderId(), request.getOrderStatus().name())
            );
        } catch (Exception e) {
            log.error("Failed to send order-status email: {}", e.getMessage());
        }

        log.info("Order status: {} {} → {}",
                order.getOrderId(), old,
                request.getOrderStatus());

        return success(200,
                "Order status updated: " + old +
                        " → " + request.getOrderStatus(),
                toOrderResponse(order));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> cancelOrder(Long orderId, Long userId, String reason) {
        Order order = orderRepo.findByIdForUpdate(orderId).orElse(null);

        if (order == null) {
            return error(404, "Order not found");
        }

        if (!order.getUserId().equals(userId)) {
            return error(403, "You are not authorized to cancel this order");
        }

        if (order.getOrderStatus() == OrderStatus.SHIPPED
                || order.getOrderStatus() == OrderStatus.OUT_FOR_DELIVERY
                || order.getOrderStatus() == OrderStatus.DELIVERED
                || order.getOrderStatus() == OrderStatus.CANCELLED
                || order.getOrderStatus() == OrderStatus.RETURNED
                || order.getOrderStatus() == OrderStatus.REFUNDED) {
            return error(400, "This order can no longer be cancelled");
        }

        order.setOrderStatus(OrderStatus.CANCELLED);
        if (reason != null && !reason.isBlank()) {
            order.setSpecialInstructions(
                    (order.getSpecialInstructions() != null ? order.getSpecialInstructions() + " | " : "")
                            + "Cancelled by customer: " + reason);
        }
        orderRepo.save(order);

        restoreStockForOrder(order);
        orderRefundService.onCancelled(order);

        try {
            emailService.sendEmail(
                    order.getCustomerEmail(),
                    "Order Cancelled — " + order.getOrderId(),
                    com.vayurathaEcom.vayuecom.util.EmailTemplates.orderCancelled(order.getCustomerName(), order.getOrderId())
            );
        } catch (Exception e) {
            log.error("Failed to send order-cancelled email: {}", e.getMessage());
        }

        addTracking(order, TrackingStatus.CANCELLED, "Order cancelled by customer" + (reason != null && !reason.isBlank() ? ": " + reason : ""), order.getCity());

        return success(200, "Order cancelled successfully", toOrderResponse(order));
    }

    /** Same sum as the app's checkout page: the discount is rounded to a full rupee. */
    /** Same rule as the app's cart: free delivery above the limit, else a flat fee. */
    private BigDecimal shippingFor(BigDecimal itemsTotal) {
        return itemsTotal.compareTo(shippingFreeAbove) > 0 ? BigDecimal.ZERO : shippingFee;
    }

    private BigDecimal afterCoupon(BigDecimal total, Long userId, String couponCode) {
        if (couponCode == null || couponCode.isBlank()) return total;
        try {
            BigDecimal percent = BigDecimal.valueOf(scoreCouponService.validate(userId, couponCode).discountPercent());
            BigDecimal discount = total.multiply(percent)
                    .divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP);
            return total.subtract(discount).max(BigDecimal.ZERO);
        } catch (org.springframework.web.server.ResponseStatusException e) {
            log.warn("Coupon {} ignored for user {}: {}", couponCode, userId, e.getReason());
            return total;
        }
    }

    private TrackingStatus mapOrderStatusToTrackingStatus(OrderStatus status) {
        return switch (status) {
            case PENDING -> null;
            case CONFIRMED -> TrackingStatus.PAYMENT_CONFIRMED;
            case PROCESSING -> TrackingStatus.PROCESSING;
            case SHIPPED -> TrackingStatus.SHIPPED;
            case OUT_FOR_DELIVERY -> TrackingStatus.OUT_FOR_DELIVERY;
            case DELIVERED -> TrackingStatus.DELIVERED;
            case CANCELLED -> TrackingStatus.CANCELLED;
            case RETURNED, REFUNDED -> null;
        };
    }

    @Override
    public ApiResponseDto<?> getOrderTracking(Long orderId) {
        Order order = orderRepo
                .findById(orderId).orElse(null);

        if (order == null) {
            return error(404, "Order not found");
        }

        List<OrderTracking> tracking =
                trackingRepo
                        .findByOrderIdOrderByUpdatedAtDesc(
                                orderId);

        return success(200,
                "Tracking for " + order.getOrderId(),
                tracking.stream()
                        .map(t -> TrackingResponse.builder()
                                .status(t.getStatus())
                                .description(t.getDescription())
                                .location(t.getLocation())
                                .updatedAt(t.getUpdatedAt())
                                .build())
                        .toList());
    }

    @Override
    public ByteArrayInputStream exportBuyers(ExportType exportType) {
        java.util.Set<Long> archivedIds = archivedOrderIds();
        List<Order> orders = orderRepo
                .findByOrderStatus(
                        OrderStatus.DELIVERED).stream()
                .filter(o -> !archivedIds.contains(o.getId()))
                .toList();

        if (orders.isEmpty()) {
            throw new RuntimeException(
                    "No buyers data found");
        }

        return fileService.export(
                orders,
                exportType,
                "VAYURATHA PRIVATE LIMITED",
                "Buyers Report",
                Order.class);
    }

    @Override
    public ByteArrayInputStream exportOrders(ExportType exportType) {
        java.util.Set<Long> archivedIds = archivedOrderIds();
        List<Order> orders = orderRepo.findAll().stream()
                .filter(o -> !archivedIds.contains(o.getId()))
                .sorted(java.util.Comparator.comparing(Order::getId))
                .toList();


        return fileService.export(
                orders,
                exportType,
                "VAYURATHA PRIVATE LIMITED",
                "Orders Report",
                Order.class);
    }

    @Override
    public ApiResponseDto<?> getNewArrivals(Long userId) {
        LocalDateTime now = LocalDateTime.now();

        List<ProductEntity> newArrivals = productRepo
                        .findByIsNewArrivalTrueAndIsActiveTrueAndNewArrivalUntilAfter(
                                now);

        if (newArrivals.isEmpty()) {
            return success(200,
                    "No new arrivals found",
                    List.of());
        }

        List<ProductEntity> sorted = newArrivals.stream()
                .sorted((a, b) -> b.getArrivedAt()
                        .compareTo(a.getArrivedAt()))
                .toList();

        return success(200,
                "New arrivals: " + sorted.size(),
                sorted.stream()
                        .map(p -> toProductResponse(p, userId))
                        .toList());
    }

    @Override
    public ApiResponseDto<?> markAsNewArrival(Long id, Integer days) {
        ProductEntity product = productRepo.findById(id).orElse(null);

        if (product == null) {
            return error(404, "Product not found");
        }

        int newArrivalDays =
                days != null ? days : 30;

        LocalDateTime now = LocalDateTime.now();

        product.setNewArrival(true);
        product.setArrivedAt(now);
        product.setNewArrivalUntil(
                now.plusDays(newArrivalDays));

        productRepo.save(product);

        log.info("New arrival marked: {} for {} days",
                product.getProductId(), newArrivalDays);

        return success(200,
                "'" + product.getProductName() +
                        "' marked as new arrival for " +
                        newArrivalDays + " days",
                toProductResponse(product, null));
    }

    @Override
    public ApiResponseDto<?> removeFromNewArrival(Long id) {
        ProductEntity product =
                productRepo.findById(id).orElse(null);

        if (product == null) {
            return error(404, "Product not found");
        }

        product.setNewArrival(false);
        product.setNewArrivalUntil(null);

        productRepo.save(product);

        return success(200,
                "'" + product.getProductName() +
                        "' removed from new arrivals",
                toProductResponse(product, null));
    }

    @Override
    public ApiResponseDto<?> getProductStats() {
        long totalProducts = productRepo.count();
        long activeProducts = productRepo.findAll().stream().filter(ProductEntity::isActive).count();
        long outOfStock = productRepo.findAll().stream().filter(p -> p.isActive() && p.getStock() == 0).count();
        long lowStock = productRepo.findAll().stream().filter(p -> p.isActive() && p.getStock() > 0 && p.getStock() < 10).count();

        java.util.Map<String, Long> stats = new java.util.HashMap<>();
        stats.put("totalProducts", totalProducts);
        stats.put("activeProducts", activeProducts);
        stats.put("outOfStock", outOfStock);
        stats.put("lowStock", lowStock);

        return ApiResponseDto.builder()
                .success(true)
                .statusCode(200)
                .message("Product stats fetched successfully")
                .data(stats)
                .build();
    }

    @Override
    public ApiResponseDto<?> getArchivedProducts() {
        List<ProductEntity> products = productRepo.findAll().stream()
                .sorted(java.util.Comparator.comparing(ProductEntity::getId))
                .filter(p -> !p.isActive())
                .toList();

        return success(200, "Archived products: " + products.size(),
                products.stream().map(p -> toProductResponse(p, null)).toList());
    }

    @Override
    @Transactional
    public ApiResponseDto<?> restoreProduct(Long id) {
        ProductEntity product = productRepo.findById(id).orElse(null);
        if (product == null) {
            return error(404, "Product not found");
        }
        product.setActive(true);
        productRepo.save(product);

        odooProductStatusService.restoreInOdoo(product.getOdooProductId());
        return success(200, "Product '" + product.getProductName() + "' restored successfully", toProductResponse(product, null));
    }

    private void addTracking(Order order,TrackingStatus status,String description,String location) {
        OrderTracking tracking =
                OrderTracking.builder()
                        .order(order)
                        .status(status)
                        .description(description)
                        .location(location)
                        .build();
        trackingRepo.save(tracking);
    }

    @Override
    public com.vayurathaEcom.vayuecom.component.imports.ImportResult<Order> importOrders(MultipartFile file) {

        com.vayurathaEcom.vayuecom.component.imports.GenericImporter.RowMapper<Order> mapper =
                new com.vayurathaEcom.vayuecom.component.imports.GenericImporter.RowMapper<>() {
                    @Override
                    public Order mapExcelRow(org.apache.poi.ss.usermodel.Row row, int rowNum) throws Exception {
                        return parseOrderRow(rowNum,
                                getCellStr(row, 0), // customerEmail
                                getCellStr(row, 1), // customerName
                                getCellStr(row, 2), // customerMobile
                                getCellStr(row, 3), // address
                                getCellStr(row, 4), // city
                                getCellStr(row, 5), // state
                                getCellStr(row, 6), // postalCode
                                getCellStr(row, 7), // productName
                                getCellStr(row, 8)  // quantity
                        );
                    }

                    @Override
                    public Order mapCsvRow(String[] cols, int rowNum) throws Exception {
                        return parseOrderRow(rowNum,
                                getCol(cols, 0), getCol(cols, 1), getCol(cols, 2), getCol(cols, 3),
                                getCol(cols, 4), getCol(cols, 5), getCol(cols, 6), getCol(cols, 7), getCol(cols, 8));
                    }

                    private String getCol(String[] cols, int i) {
                        return i < cols.length ? cols[i].trim() : "";
                    }
                };

        com.vayurathaEcom.vayuecom.component.imports.GenericImporter.DuplicateChecker<Order> checker =
                (item, existing) -> null; // orders always created fresh, no duplicate check needed

        var result = fileService.importFile(file, mapper, checker);

        // persist successfully parsed orders, each with its own unique order ID
        java.util.Set<String> usedIds = new java.util.HashSet<>();
        for (Order order : result.getSuccessItems()) {
            String orderId = generateOrderId(usedIds);
            usedIds.add(orderId);
            order.setOrderId(orderId);
            orderRepo.save(order);
        }

        return result;
    }

    private String getCellStr(org.apache.poi.ss.usermodel.Row row, int column) {
        org.apache.poi.ss.usermodel.Cell cell = row.getCell(
                column,
                org.apache.poi.ss.usermodel.Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null) {
            return "";
        }

        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf((long) cell.getNumericCellValue());
            default -> "";
        };
    }

    private Order parseOrderRow(int rowNum, String email, String name, String mobile, String address,
                                String city, String state, String postalCode, String productName, String qtyStr) throws Exception {

        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new Exception("No registered customer found with email: " + email));

        var product = productRepo.findByProductNameIgnoreCase(productName)
                .orElseThrow(() -> new Exception("Product not found: " + productName));

        int quantity = Integer.parseInt(qtyStr.trim());
        java.math.BigDecimal unitPrice = product.getPrice();
        java.math.BigDecimal total = unitPrice.multiply(java.math.BigDecimal.valueOf(quantity));

        Order order = Order.builder()
                .userId(user.getId())
                .customerName(name)
                .customerEmail(email)
                .customerMobile(mobile)
                .address(address)
                .city(city)
                .state(state)
                .postalCode(postalCode)
                .totalAmount(total)
                .paymentStatus(com.vayurathaEcom.vayuecom.enums.PaymentStatus.PENDING)
                .orderStatus(com.vayurathaEcom.vayuecom.enums.OrderStatus.PENDING)
                .build();

        OrderItem item = OrderItem.builder()
                .order(order)
                .product(product)
                .quantity(quantity)
                .unitPrice(unitPrice)
                .totalPrice(total)
                .build();

        order.setItems(java.util.List.of(item));
        return order;
    }

    /** Orders archived from the Bookings screen (lead type PRODUCT). */
    private java.util.Set<Long> archivedOrderIds() {
        return archivedRecordRepository
                .findByLeadType(com.vayurathaEcom.vayuecom.enums.LeadType.PRODUCT)
                .stream()
                .map(com.vayurathaEcom.vayuecom.enitity.ArchivedRecord::getEntityId)
                .collect(java.util.stream.Collectors.toSet());
    }

    private String generateOrderId(java.util.Set<String> excludeIds) {
        long count = orderRepo.count() + 1;
        String candidate;
        do {
            candidate = String.format("ORD%06d", count);
            count++;
        } while (orderRepo.existsByOrderId(candidate) || excludeIds.contains(candidate));
        return candidate;
    }

    private void updateProductRating(Long productId) {
        Double avg = reviewRepo
                .getAverageRating(productId);
        Integer total = reviewRepo
                .getTotalReviews(productId);

        productRepo.updateRating(
                productId,
                avg != null ? avg : 0.0,
                total != null ? total : 0);
    }

    public ProductResponse toProductResponse(ProductEntity p, Long userId) {
        boolean wishlisted = userId != null
                && wishlistRepo.existsByUserIdAndItemTypeAndItemId(
                userId, WishlistItemType.PRODUCTS, p.getId());
        boolean inCart = userId != null
                && cartRepo.existsByUserIdAndItemTypeAndItemId(
                userId, CartItemType.PRODUCTS, p.getId());

        boolean isNewArrival = p.isNewArrival() && p.getNewArrivalUntil() != null && p.getNewArrivalUntil()
                .isAfter(LocalDateTime.now());
        return ProductResponse.builder()
                .id(p.getId())
                .productId(p.getProductId())
                .odooProductId(p.getOdooProductId())    
                .productName(p.getProductName())
                .description(p.getDescription())
                .price(p.getPrice())
                .discountPrice(p.getDiscountPrice())
                .stock(p.getStock())
                .inStock(p.getStock() > 0)
                .category(p.getCategory())
                .brand(p.getBrand())
                .mainImage(p.getMainImage())
                .images(p.getImages())
                .videoUrl(p.getVideoUrl())
                .highlights(p.getHighlights())
                .specifications(p.getSpecifications())
                .isFeatured(p.isFeatured())
                .averageRating(p.getAverageRating())
                .totalReviews(p.getTotalReviews())
                .totalSold(p.getTotalSold())
                .createdAt(p.getCreatedAt())
                .isNewArrival(isNewArrival)
                .arrivedAt(p.getArrivedAt())
                .newArrivalUntil(p.getNewArrivalUntil())
                .active(p.isActive())
                .isWishlisted(wishlisted)
                .isInCart(inCart)
                .build();
    }

    private static boolean hasFile(MultipartFile file) {
        return file != null && !file.isEmpty();
    }

    private ProductReviewResponse toReviewResponse(ProductReview r) {
        return com.vayurathaEcom.vayuecom.service.products.ProductReviewService.toResponse(r);
    }

    private OrderResponse toOrderResponse(Order o) {
        List<TrackingResponse> tracking =
                trackingRepo
                        .findByOrderIdOrderByUpdatedAtDesc(
                                o.getId())
                        .stream()
                        .map(t -> TrackingResponse.builder()
                                .status(t.getStatus())
                                .description(t.getDescription())
                                .location(t.getLocation())
                                .updatedAt(t.getUpdatedAt())
                                .build())
                        .toList();

        List<OrderItemResponse> items =
                o.getItems() != null
                        ? o.getItems().stream()
                          .map(i ->
                                  OrderItemResponse.builder()
                                  .productId(
                                          i.getProduct()
                                          .getId())
                                  .productName(
                                          i.getProduct()
                                          .getProductName())
                                  .productImage(
                                          i.getProduct()
                                          .getMainImage())
                                  .quantity(i.getQuantity())
                                  .unitPrice(i.getUnitPrice())
                                  .totalPrice(
                                          i.getTotalPrice())
                                  .build())
                          .toList()
                        : List.of();

        return OrderResponse.builder()
                .id(o.getId())
                .orderId(o.getOrderId())
                .userId(o.getUserId())
                .customerName(o.getCustomerName())
                .customerEmail(o.getCustomerEmail())
                .customerMobile(o.getCustomerMobile())
                .address(o.getAddress())
                .city(o.getCity())
                .state(o.getState())
                .postalCode(o.getPostalCode())
                .items(items)
                .totalAmount(o.getTotalAmount())
                .shippingFee(o.getShippingFee())
                .paymentId(o.getPaymentId())
                .paymentStatus(o.getPaymentStatus())
                .orderStatus(o.getOrderStatus())
                .specialInstructions(
                        o.getSpecialInstructions())
                .tracking(tracking)
                .orderedAt(o.getOrderedAt())
                .refundAmount(o.getRefundAmount())
                .refundStatus(o.getRefundStatus())
                .refundId(o.getRefundId())
                .refundFailureReason(o.getRefundFailureReason())
                .refundedAt(o.getRefundedAt())
                .courierName(o.getCourierName())
                .trackingNumber(o.getTrackingNumber())
                .trackingUrl(o.getTrackingUrl())
                .shipmentUpdatedAt(o.getShipmentUpdatedAt())
                .build();
    }

    private ApiResponseDto<?> success(int code, String msg, Object data) {
        return ApiResponseDto.builder()
                .success(true).statusCode(code)
                .message(msg).data(data).build();
    }

    private ApiResponseDto<?> error(int code, String msg) {
        return ApiResponseDto.builder()
                .success(false).statusCode(code)
                .message(msg).build();
    }

    private record OrderItemValidated(
            ProductEntity product,
            Integer quantity,
            BigDecimal unitPrice,
            BigDecimal totalPrice) {}

    private String buildSuccessMessage(PaymentType type, String orderId, BigDecimal total) {
        return switch (type) {
            case CASH_ON_DELIVERY ->
                    "Order " + orderId +
                            " placed! Pay ₹" + total +
                            " on delivery";
            case UPI ->
                    "Order " + orderId +
                            " confirmed! UPI payment received";
            case GOOGLE_PAY ->
                    "Order " + orderId +
                            " confirmed! Google Pay payment received";
            case CREDIT_CARD, DEBIT_CARD ->
                    "Order " + orderId +
                            " confirmed! Card payment successful";
            case NET_BANKING ->
                    "Order " + orderId +
                            " confirmed! Net banking payment done";
            case WALLET ->
                    "Order " + orderId +
                            " confirmed! Wallet payment successful";
            case RAZORPAY ->
                    "Order " + orderId +
                            " confirmed! Razorpay payment successful";
        };
    }

    private void restoreStockForOrder(Order order) {
        if (order.getItems() == null || order.getPaymentType() == null) {
            return;
        }

        for (OrderItem item : order.getItems()) {
            ProductEntity product = item.getProduct();
            if (product == null || item.getQuantity() == null || item.getQuantity() <= 0) {
                continue;
            }

            productRepo.restoreStockAndDecrementSold(product.getId(), item.getQuantity());
            odooStockPushService.adjustStock(product.getId(), item.getQuantity());

            log.info("Stock restored: {} qty={} (order {})",
                    product.getProductId(), item.getQuantity(), order.getOrderId());
        }
    }
}
