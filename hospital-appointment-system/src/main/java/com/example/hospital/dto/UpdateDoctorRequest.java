package com.example.hospital.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record UpdateDoctorRequest(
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
