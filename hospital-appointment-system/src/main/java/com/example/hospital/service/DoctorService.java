package com.example.hospital.service;

import com.example.hospital.dto.CreateDoctorRequest;
import com.example.hospital.dto.DoctorResponse;
import com.example.hospital.dto.PageResponse;
import com.example.hospital.dto.UpdateDoctorRequest;
import com.example.hospital.entity.Doctor;
import com.example.hospital.entity.Role;
import com.example.hospital.entity.User;
import com.example.hospital.exception.BusinessRuleException;
import com.example.hospital.exception.ConflictException;
import com.example.hospital.exception.ResourceNotFoundException;
import com.example.hospital.repository.AppointmentRepository;
import com.example.hospital.repository.DoctorRepository;
import com.example.hospital.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;

    public DoctorService(DoctorRepository doctorRepository, UserRepository userRepository,
                         AppointmentRepository appointmentRepository, PasswordEncoder passwordEncoder) {
        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public DoctorResponse create(CreateDoctorRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account already exists for email: " + email);
        }
        User user = userRepository.save(new User(email, passwordEncoder.encode(request.password()), Role.DOCTOR));

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setFirstName(request.firstName().trim());
        doctor.setLastName(request.lastName().trim());
        doctor.setSpecialization(request.specialization().trim());
        doctor.setPhone(request.phone());
        doctor.setConsultationFee(request.consultationFee());
        doctor.setSlotDurationMinutes(request.slotDurationMinutes());
        return DoctorResponse.from(doctorRepository.save(doctor));
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorResponse> search(String specialization, String keyword, int page, int size) {
        Specification<Doctor> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            if (specialization != null && !specialization.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("specialization")),
                        "%" + specialization.trim().toLowerCase() + "%"));
            }
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("firstName")), like),
                        cb.like(cb.lower(root.get("lastName")), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        PageRequest pageable = PageRequest.of(page, size, Sort.by("lastName", "firstName"));
        return PageResponse.from(doctorRepository.findAll(spec, pageable).map(DoctorResponse::from));
    }

    @Transactional(readOnly = true)
    public DoctorResponse getById(Long id) {
        return DoctorResponse.from(find(id));
    }

    public DoctorResponse update(Long id, UpdateDoctorRequest request) {
        Doctor doctor = doctorRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", id));

        // Changing the slot length while future appointments exist would misalign the slot grid.
        if (request.slotDurationMinutes() != doctor.getSlotDurationMinutes()
                && appointmentRepository.existsFutureActive(id, LocalDate.now())) {
            throw new BusinessRuleException(
                    "Slot duration cannot be changed while the doctor has upcoming appointments");
        }
        doctor.setFirstName(request.firstName().trim());
        doctor.setLastName(request.lastName().trim());
        doctor.setSpecialization(request.specialization().trim());
        doctor.setPhone(request.phone());
        doctor.setConsultationFee(request.consultationFee());
        doctor.setSlotDurationMinutes(request.slotDurationMinutes());
        return DoctorResponse.from(doctorRepository.save(doctor));
    }

    /** Soft delete: the doctor stops appearing in searches and can no longer log in or be booked. */
    public void deactivate(Long id) {
        Doctor doctor = doctorRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", id));
        if (appointmentRepository.existsFutureActive(id, LocalDate.now())) {
            throw new BusinessRuleException("Doctor has upcoming appointments; cancel or complete them first");
        }
        doctor.setActive(false);
        doctor.getUser().setEnabled(false);
    }
}
