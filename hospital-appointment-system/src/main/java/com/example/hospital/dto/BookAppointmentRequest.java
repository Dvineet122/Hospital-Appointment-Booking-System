package com.example.hospital.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalTime;

public record BookAppointmentRequest(
        @NotNull(message = "Doctor id is required")
        @Positive(message = "Doctor id must be positive")
        Long doctorId,

        @NotNull(message = "Appointment date is required")
        @FutureOrPresent(message = "Appointment date cannot be in the past")
        LocalDate appointmentDate,

        @NotNull(message = "Start time is required (HH:mm)")
        LocalTime startTime,

        @Size(max = 255, message = "Reason must not exceed 255 characters")
        String reason
) {
}
