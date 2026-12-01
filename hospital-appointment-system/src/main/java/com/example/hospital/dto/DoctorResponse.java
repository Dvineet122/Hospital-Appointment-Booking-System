package com.example.hospital.dto;

import com.example.hospital.entity.Doctor;

import java.math.BigDecimal;

public record DoctorResponse(
        Long id,
        String firstName,
        String lastName,
        String specialization,
        String phone,
        BigDecimal consultationFee,
        int slotDurationMinutes,
        boolean active
) {
    public static DoctorResponse from(Doctor d) {
        return new DoctorResponse(d.getId(), d.getFirstName(), d.getLastName(), d.getSpecialization(),
                d.getPhone(), d.getConsultationFee(), d.getSlotDurationMinutes(), d.isActive());
    }
}
