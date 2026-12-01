package com.example.hospital.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateDoctorRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 120, message = "Email must not exceed 120 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password,

        @NotBlank(message = "First name is required")
        @Size(max = 50, message = "First name must not exceed 50 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 50, message = "Last name must not exceed 50 characters")
        String lastName,

        @NotBlank(message = "Specialization is required")
        @Size(max = 100, message = "Specialization must not exceed 100 characters")
        String specialization,

        @Pattern(regexp = "^$|^[+]?[0-9\\-\\s]{7,20}$", message = "Phone number is invalid")
        String phone,

        @NotNull(message = "Consultation fee is required")
        @DecimalMin(value = "0.00", message = "Consultation fee cannot be negative")
        @Digits(integer = 8, fraction = 2, message = "Consultation fee must have at most 2 decimal places")
        BigDecimal consultationFee,

        @NotNull(message = "Slot duration is required")
        @Min(value = 10, message = "Slot duration must be at least 10 minutes")
        @Max(value = 120, message = "Slot duration must be at most 120 minutes")
        Integer slotDurationMinutes
) {
}
