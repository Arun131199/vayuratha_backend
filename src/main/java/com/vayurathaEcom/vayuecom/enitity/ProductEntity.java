package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "products")
public class ProductEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "Id",order = 0,skip = true)
    private Long id;

    @Column(unique = true, nullable = false)
    @ExportColumn(header = "Product ID", order = 1)
    private String productId;

    @Column(nullable = false)
    @ExportColumn(header = "Product Name",order = 2)
    private String productName;

    @Column(nullable = false,columnDefinition = "TEXT")
    @ExportColumn(header = "Description", order = 3)
    private String description;

    @Column(nullable = false,precision = 10, scale = 2)
    @ExportColumn(header = "Price", order = 4)
    private BigDecimal price;

    @Column(name = "discount_price",precision = 10, scale = 2)
    @ExportColumn(header = "Discount Price",order = 5)
    private BigDecimal discountPrice;

    @Column(nullable = false)
    @ExportColumn(header = "Stock", order = 6)
    @Builder.Default
    private Integer stock = 0;

    @Column(nullable = false, length = 60)
    @ExportColumn(header = "Category", order = 7)
    private String category;

    @Column(nullable = false)
    @ExportColumn(header = "Brand", order = 8)
    private String brand;

    @Column(name = "main_image")
    @ExportColumn(header = "Main Image", order = 9)
    private String mainImage;

    @ElementCollection
    @CollectionTable(name = "product_images",joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "image_url",columnDefinition = "TEXT")
    private List<String> images;

    @Column(name = "video_url", columnDefinition = "TEXT")
    private String videoUrl;

    @ElementCollection
    @CollectionTable(name = "product_highlights",joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "highlight",columnDefinition = "TEXT")
    @ExportColumn(header = "Highlights", order = 10)
    private List<String> highlights;

    @ElementCollection
    @CollectionTable(name = "product_specifications",joinColumns = @JoinColumn(name = "product_id"))
    @MapKeyColumn(name = "spec_key")
    @Column(name = "spec_value",columnDefinition = "TEXT")
    private java.util.Map<String, String> specifications;

    @Column(name = "odoo_product_id", unique = true)
    private Integer odooProductId;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    @Column(name = "is_featured")
    @Builder.Default
    private boolean isFeatured = false;

    @Column(name = "average_rating")
    @ExportColumn(header = "Rating", order = 11)
    @Builder.Default
    private Double averageRating = 0.0;

    @Column(name = "total_reviews")
    @Builder.Default
    private Integer totalReviews = 0;

    @Column(name = "total_sold")
    @ExportColumn(header = "Total Sold", order = 12)
    @Builder.Default
    private Integer totalSold = 0;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    @ExportColumn(header = "Created At", order = 13)
    private LocalDateTime createdAt;

    @Column(name = "is_new_arrival")
    @Builder.Default
    @ExportColumn(header = "New Arrival", order = 14)
    private boolean isNewArrival = false;

    @Column(name = "arrived_at")
    @ExportColumn(header = "Arrived At", order = 15)
    private LocalDateTime arrivedAt;

    @Column(name = "new_arrival_until")
    private LocalDateTime newArrivalUntil;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}