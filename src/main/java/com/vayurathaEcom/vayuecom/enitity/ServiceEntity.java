package com.vayurathaEcom.vayuecom.enitity;

import com.vayurathaEcom.vayuecom.component.export.ExportColumn;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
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

    @Column(nullable = false)
    @ExportColumn(header = "Service Image",order = 7)
    private String serviceImage;

    @Column(nullable = false,name = "media_url", columnDefinition = "TEXT")
    @ExportColumn(header = "Photos",order = 10)
    @ElementCollection
    @CollectionTable(
            name = "service_media",
            joinColumns = @JoinColumn(name = "service_id")
    )
    private List<String> photos;

    @CreationTimestamp
    @Column(nullable = false)
    @ExportColumn(header = "Created At",order = 8)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    @ExportColumn(header = "Updated At",order = 9)
    private LocalDateTime updatedAt;

    @Column
    @ExportColumn(header = "Category", order = 10)
    private String category;

    @Column
    @ExportColumn(header = "Active", order = 12)
    @Builder.Default
    private Boolean active = true;
}


