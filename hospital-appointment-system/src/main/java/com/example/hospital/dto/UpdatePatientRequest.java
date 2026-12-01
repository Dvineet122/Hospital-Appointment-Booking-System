package com.example.hospital.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record UpdatePatientRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 50, message = "First name must not exceed 50 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 50, message = "Last name must not exceed 50 characters")
        String lastName,

        @Pattern(regexp = "^$|^[+]?[0-9\\-\\s]{7,20}$", message = "Phone number is invalid")
        String phone,

        @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth
) {
}
