package com.example.hospital.service;

import com.example.hospital.dto.*;
import com.example.hospital.entity.*;
import com.example.hospital.exception.BusinessRuleException;
import com.example.hospital.exception.ConflictException;
import com.example.hospital.exception.ResourceNotFoundException;
import com.example.hospital.repository.AppointmentRepository;
import com.example.hospital.repository.DoctorAvailabilityRepository;
import com.example.hospital.repository.DoctorRepository;
import com.example.hospital.repository.PatientRepository;
import com.example.hospital.security.AppUserDetails;
import com.example.hospital.security.CurrentUser;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Double-booking prevention works in three layers:
 *  1. Pessimistic lock (SELECT ... FOR UPDATE) on the doctor row: concurrent bookings for the same
 *     doctor queue up, so the "is the slot free?" check and the insert are atomic.
 *  2. Overlap checks for the doctor AND for the patient (a patient cannot be in two places at once).
 *  3. A database unique key on (doctor, date, start time, active flag) as the final safety net.
 * Lock order is always doctor, then patient, so two bookings can never deadlock each other.
 */
@Service
@Transactional
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final DoctorAvailabilityRepository availabilityRepository;
    private final int cancellationCutoffHours;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              DoctorRepository doctorRepository,
                              PatientRepository patientRepository,
                              DoctorAvailabilityRepository availabilityRepository,
                              @Value("${app.booking.cancellation-cutoff-hours}") int cancellationCutoffHours) {
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.availabilityRepository = availabilityRepository;
        this.cancellationCutoffHours = cancellationCutoffHours;
    }

    // ---------------------------------------------------------------- book
    public AppointmentResponse book(BookAppointmentRequest request) {
        AppUserDetails user = CurrentUser.get();
        Long patientId = patientRepository.findByUserId(user.getId())
                .orElseThrow(() -> new BusinessRuleException("No patient profile exists for the current user"))
                .getId();

        // Lock order: doctor first, then patient.
        Doctor doctor = doctorRepository.findByIdForUpdate(request.doctorId())
                .filter(Doctor::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", request.doctorId()));
        Patient patient = patientRepository.findByIdForUpdate(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", patientId));

        LocalDate date = request.appointmentDate();
        LocalTime start = request.startTime();
        LocalTime end = start.plusMinutes(doctor.getSlotDurationMinutes());

        if (!end.isAfter(start)) {
            throw new BusinessRuleException("Appointment cannot run past midnight");
        }
        if (!date.atTime(start).isAfter(LocalDateTime.now())) {
            throw new BusinessRuleException("Appointment must be in the future");
        }
        if (!fitsAvailability(doctor, date, start, end)) {
            throw new BusinessRuleException("Doctor is not available at the requested time. "
                    + "Use GET /api/doctors/" + doctor.getId() + "/slots?date=" + date + " to see valid slots");
        }
        if (appointmentRepository.existsDoctorOverlap(doctor.getId(), date, start, end)) {
            throw new ConflictException("This time slot is already booked");
        }
        if (appointmentRepository.existsPatientOverlap(patient.getId(), date, start, end)) {
            throw new ConflictException("You already have an appointment at this time");
        }

        Appointment saved = appointmentRepository.save(
                new Appointment(doctor, patient, date, start, end, request.reason()));
        return AppointmentResponse.from(saved);
    }

    // ---------------------------------------------------------------- cancel
    public AppointmentResponse cancel(Long id, CancelRequest request) {
        AppUserDetails user = CurrentUser.get();
        // Row lock: two simultaneous cancellations cannot both succeed.
        Appointment appointment = appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
        ensureCanAccess(appointment, user);

        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new ConflictException("Only booked appointments can be cancelled (current status: "
                    + appointment.getStatus() + ")");
        }
        LocalDateTime startsAt = appointment.startDateTime();
        LocalDateTime now = LocalDateTime.now();
        if (!startsAt.isAfter(now)) {
            throw new BusinessRuleException("Appointments that have already started cannot be cancelled");
        }
        if (user.getRole() == Role.PATIENT && now.plusHours(cancellationCutoffHours).isAfter(startsAt)) {
            throw new BusinessRuleException("Appointments can only be cancelled at least "
                    + cancellationCutoffHours + " hours before the start time");
        }

        String reason = request == null ? null : request.reason();
        appointment.cancel(user.getRole(), reason);
        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }

    // ---------------------------------------------------------------- complete
    public AppointmentResponse complete(Long id) {
        AppUserDetails user = CurrentUser.get();
        Appointment appointment = appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", id));

        if (!appointment.getDoctor().getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Only the treating doctor can complete this appointment");
        }
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new ConflictException("Only booked appointments can be completed (current status: "
                    + appointment.getStatus() + ")");
        }
        if (appointment.startDateTime().isAfter(LocalDateTime.now())) {
            throw new BusinessRuleException("The appointment has not started yet");
        }
        appointment.complete();
        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }

    // ---------------------------------------------------------------- read
    @Transactional(readOnly = true)
    public AppointmentResponse getById(Long id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
        ensureCanAccess(appointment, CurrentUser.get());
        return AppointmentResponse.from(appointment);
    }

    /**
     * Role-scoped listing: patients see only their own appointments, doctors only theirs,
     * admins can filter by any doctor/patient.
     */
    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> list(AppointmentStatus status, LocalDate from, LocalDate to,
                                                  Long doctorId, Long patientId, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessRuleException("'from' date must not be after 'to' date");
        }
        AppUserDetails user = CurrentUser.get();
        Long scopedDoctorId = doctorId;
        Long scopedPatientId = patientId;

        if (user.getRole() == Role.PATIENT) {
            scopedPatientId = patientRepository.findByUserId(user.getId())
                    .orElseThrow(() -> new BusinessRuleException("No patient profile exists for the current user"))
                    .getId();
        } else if (user.getRole() == Role.DOCTOR) {
            scopedDoctorId = doctorRepository.findByUserId(user.getId())
                    .orElseThrow(() -> new BusinessRuleException("No doctor profile exists for the current user"))
                    .getId();
        }

        final Long dId = scopedDoctorId;
        final Long pId = scopedPatientId;
        Specification<Appointment> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (dId != null) predicates.add(cb.equal(root.get("doctor").get("id"), dId));
            if (pId != null) predicates.add(cb.equal(root.get("patient").get("id"), pId));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("appointmentDate"), from));
            if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("appointmentDate"), to));
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "appointmentDate").and(Sort.by(Sort.Direction.DESC, "startTime")));
        return PageResponse.from(appointmentRepository.findAll(spec, pageable).map(AppointmentResponse::from));
    }

    // ---------------------------------------------------------------- helpers
    private boolean fitsAvailability(Doctor doctor, LocalDate date, LocalTime start, LocalTime end) {
        int slot = doctor.getSlotDurationMinutes();
        return availabilityRepository
                .findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(doctor.getId(), date.getDayOfWeek())
                .stream()
                .anyMatch(w -> !start.isBefore(w.getStartTime())
                        && !end.isAfter(w.getEndTime())
                        && Duration.between(w.getStartTime(), start).toMinutes() % slot == 0);
    }

    private void ensureCanAccess(Appointment appointment, AppUserDetails user) {
        if (user.getRole() == Role.ADMIN) {
            return;
        }
        Long ownerUserId = user.getRole() == Role.DOCTOR
                ? appointment.getDoctor().getUser().getId()
                : appointment.getPatient().getUser().getId();
        if (!ownerUserId.equals(user.getId())) {
            throw new AccessDeniedException("This appointment does not belong to you");
        }
    }
}
