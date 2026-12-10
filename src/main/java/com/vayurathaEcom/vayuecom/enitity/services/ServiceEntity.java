package com.vayurathaEcom.vayuecom.enitity.services;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import jakarta.persistence.*;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "services")
@Builder
public class ServiceEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ExportColumn(header = "Id",order = 0,skip = true)
    private Long id;

    @Column(unique = true)
    @ExportColumn(header = "Service ID",order = 1)
    private String serviceId;

    @Column(nullable = false, unique = false)
    @ExportColumn(header = "Service Name",order = 2)
    private String serviceName;

    @Column(nullable = false,columnDefinition = "TEXT")
    @ExportColumn(header = "About Service",order = 3)
    @Size(min = 10, max = 5000, message = "About service must be between 10-5000 characters")
    private String aboutService;

    @Column(nullable = false)
    @ExportColumn(header = "",order = 4)
    @ElementCollection
    @CollectionTable(
            name = "service_use_cases",
            joinColumns = @JoinColumn(name = "service_id")
    )
    private List<String> useCases;

    @Column(nullable = false)
    @ExportColumn(header = "Traditional Specification",order = 5)
    @ElementCollection
    @CollectionTable(
            name = "service_traditional_specific",
            joinColumns =  @JoinColumn(name = "service_id")
    )
    private List<String> traditionalSpecific;

    @Column(nullable = false)
    @ExportColumn(header = "Drone Specification",order = 6)
    @ElementCollection
    @CollectionTable(
            name = "service_drone_specific",
            joinColumns = @JoinColumn(name = "service_id")
    )
    private List<String> droneSpecific;

    @Column(name = "service_image", nullable = false, length = 1000)
    @ExportColumn(header = "Service Image", order = 7)
    private String serviceImage;

    @Column(nullable = false,name = "media_url", columnDefinition = "TEXT")
    @ExportColumn(header = "Photos",order = 13)
    @ElementCollection
    @CollectionTable(
            name = "service_media",
            joinColumns = @JoinColumn(name = "service_id")
    )
    private List<String> photos;

    private BigDecimal basePrice;
    private Integer durationMinutes;

    @CreationTimestamp
    @Column(nullable = false)
    @ExportColumn(header = "Created At",order = 8)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    @ExportColumn(header = "Updated At",order = 9)
    private LocalDateTime updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private ServiceCategory serviceCategory;

    @Column
    @ExportColumn(header = "Category", order = 10)
    private String category;

    @Column
    @ExportColumn(header = "Active", order = 12)
    @Builder.Default
    private Boolean active = true;

    @OneToMany(mappedBy = "service", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("displayOrder ASC, id ASC")
    @ExportColumn(header = "Package",order=14)
    @JsonManagedReference
    @Builder.Default
    private List<ServicePackage> packages = new ArrayList<>();


}


