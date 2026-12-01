package com.example.hospital.service;

import com.example.hospital.dto.PageResponse;
import com.example.hospital.dto.PatientResponse;
import com.example.hospital.dto.UpdatePatientRequest;
import com.example.hospital.entity.Patient;
import com.example.hospital.exception.BusinessRuleException;
import com.example.hospital.exception.ResourceNotFoundException;
import com.example.hospital.repository.PatientRepository;
import com.example.hospital.security.CurrentUser;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PatientService {

    private final PatientRepository patientRepository;

    public PatientService(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    @Transactional(readOnly = true)
    public PatientResponse getMe() {
        return PatientResponse.from(currentPatient());
    }

    public PatientResponse updateMe(UpdatePatientRequest request) {
        Patient patient = currentPatient();
        patient.setFirstName(request.firstName().trim());
        patient.setLastName(request.lastName().trim());
        patient.setPhone(request.phone());
        patient.setDateOfBirth(request.dateOfBirth());
        return PatientResponse.from(patientRepository.save(patient));
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientResponse> search(String keyword, int page, int size) {
        Specification<Patient> spec = (root, query, cb) -> {
            if (keyword == null || keyword.isBlank()) {
                return cb.conjunction();
            }
            String like = "%" + keyword.trim().toLowerCase() + "%";
            Predicate p = cb.or(
                    cb.like(cb.lower(root.get("firstName")), like),
                    cb.like(cb.lower(root.get("lastName")), like),
                    cb.like(cb.lower(root.get("phone")), like));
            return p;
        };
        PageRequest pageable = PageRequest.of(page, size, Sort.by("lastName", "firstName"));
        return PageResponse.from(patientRepository.findAll(spec, pageable).map(PatientResponse::from));
    }

    @Transactional(readOnly = true)
    public PatientResponse getById(Long id) {
        return PatientResponse.from(patientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", id)));
    }

    private Patient currentPatient() {
        return patientRepository.findByUserId(CurrentUser.get().getId())
                .orElseThrow(() -> new BusinessRuleException("No patient profile exists for the current user"));
    }
}
