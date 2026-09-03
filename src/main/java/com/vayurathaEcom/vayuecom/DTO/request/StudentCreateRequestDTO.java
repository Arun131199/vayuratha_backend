package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class StudentCreateRequestDTO {

    @NotBlank(message = "Full name is required")
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email address")
    private String email;

    @NotBlank(message = "Phone number is required")
    @Pattern(
            regexp = "^[6-9]\\d{9}$",
            message = "Invalid phone number"
    )
    private String mobile;

    @NotNull(message = "Course ID is required")
    private Long courseId;

    @NotBlank(message = "Enrollment date is required")
    private String enrollmentDate;

    @NotBlank(message = "Status is required")
    private String status;

    @NotNull(message = "Progress is required")
    @Min(value = 0, message = "Progress cannot be less than 0")
    @Max(value = 100, message = "Progress cannot be greater than 100")
    private Integer progress;

    @NotBlank(message = "Emergency contact is required")
    @Pattern(
            regexp = "^[6-9]\\d{9}$",
            message = "Invalid emergency contact"
    )
    private String emergencyContact;

    @NotBlank(message = "Address is required")
    private String address;

    private String note;
}