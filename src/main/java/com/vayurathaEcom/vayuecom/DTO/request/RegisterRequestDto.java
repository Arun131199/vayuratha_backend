package com.vayurathaEcom.vayuecom.DTO.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequestDto {

	@NotBlank(message = "Name is required")
	private String name;

	@Email
	@NotBlank(message = "Email is required")
	private String email;

	@NotBlank(message = "Mobile is required")
	@Pattern(regexp = "^[6-9]\\d{9}$", message = "Invalid Mobile Number")
	private String mobile;

	private String profileImage;

	private String referralCode;


	@NotBlank(message = "Password is required")
	@Size(min = 8, message = "Password must be at least 8 characters")
	private String password;

	@NotBlank(message = "Confirm Password is required")
	private String confirmPassword;

}