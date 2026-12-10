package com.vayurathaEcom.vayuecom.DTO.request;

import com.vayurathaEcom.vayuecom.enums.ExportType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ServiceRequestDTO {
    @NotBlank(message = "Service name is required")
    @Size(min = 3, max = 100,
            message = "Service name must be " +
                    "between 3-100 characters")
    private String serviceName;

    @NotBlank(message = "Service Id is required")
    private String serviceId;

    @NotBlank(message = "About service is required")
    @Size(min = 10, max = 2000,
            message = "About service must be " +
                    "between 10-2000 characters")
    private String aboutService;

    @NotEmpty(message = "At least one use case required")
    @Size(max = 20,
            message = "Maximum 20 use cases allowed")
    @NotBlank(message =
            "Use case cannot be empty")
    private List<String> useCases;

    @NotEmpty(message =
            "At least one traditional " +
                    "specification required")
    @Size(max = 20,
            message = "Maximum 20 specifications allowed")
    @NotBlank(message =
            "Traditional spec cannot be empty")
    private List<String> traditionalSpecific;

    @NotEmpty(message =
            "At least one drone " +
                    "specification required")
    @Size(max = 20,
            message = "Maximum 20 specifications allowed")
    @NotBlank(message =
            "Drone spec cannot be empty")
    private List<String> droneSpecific;
    private Long categoryId;
    private String category;
    private Boolean active;
    private String search;

    @Builder.Default
    private Integer page = 0;
    @Builder.Default
    private Integer size = 10;

    @Builder.Default
    private String sortBy = "createdAt";
    @Builder.Default
    private String sortDirection = "DESC";

    private ExportType exportType;
}
