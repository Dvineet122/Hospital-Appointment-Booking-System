package com.example.hospital.dto;

import com.example.hospital.entity.Patient;

import java.time.LocalDate;

public record PatientResponse(Long id, String firstName, String lastName, String phone, LocalDate dateOfBirth) {

    public static PatientResponse from(Patient p) {
        return new PatientResponse(p.getId(), p.getFirstName(), p.getLastName(), p.getPhone(), p.getDateOfBirth());
    }
}
