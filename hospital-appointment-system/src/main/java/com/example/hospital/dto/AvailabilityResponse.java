package com.example.hospital.dto;

import com.example.hospital.entity.DoctorAvailability;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record AvailabilityResponse(Long id, Long doctorId, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime) {

    public static AvailabilityResponse from(DoctorAvailability a) {
        return new AvailabilityResponse(a.getId(), a.getDoctor().getId(), a.getDayOfWeek(),
                a.getStartTime(), a.getEndTime());
    }
}
