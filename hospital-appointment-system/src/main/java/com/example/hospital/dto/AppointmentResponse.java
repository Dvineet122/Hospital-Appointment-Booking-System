package com.example.hospital.dto;

import com.example.hospital.entity.Appointment;
import com.example.hospital.entity.AppointmentStatus;
import com.example.hospital.entity.Role;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record AppointmentResponse(
        Long id,
        Long doctorId,
        String doctorName,
        String specialization,
        Long patientId,
        String patientName,
        LocalDate appointmentDate,
        LocalTime startTime,
        LocalTime endTime,
        AppointmentStatus status,
        String reason,
        String cancelReason,
        Role cancelledBy,
        LocalDateTime cancelledAt,
        LocalDateTime createdAt
) {
    public static AppointmentResponse from(Appointment a) {
        return new AppointmentResponse(
                a.getId(),
                a.getDoctor().getId(),
                a.getDoctor().getFullName(),
                a.getDoctor().getSpecialization(),
                a.getPatient().getId(),
                a.getPatient().getFullName(),
                a.getAppointmentDate(),
                a.getStartTime(),
                a.getEndTime(),
                a.getStatus(),
                a.getReason(),
                a.getCancelReason(),
                a.getCancelledBy(),
                a.getCancelledAt(),
                a.getCreatedAt());
    }
}
