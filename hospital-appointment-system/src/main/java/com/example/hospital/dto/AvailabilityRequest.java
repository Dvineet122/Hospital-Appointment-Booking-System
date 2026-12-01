package com.example.hospital.dto;

import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record AvailabilityRequest(
        @NotNull(message = "Day of week is required (MONDAY..SUNDAY)") DayOfWeek dayOfWeek,
        @NotNull(message = "Start time is required (HH:mm)") LocalTime startTime,
        @NotNull(message = "End time is required (HH:mm)") LocalTime endTime
) {
}
