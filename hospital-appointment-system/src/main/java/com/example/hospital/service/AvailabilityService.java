package com.example.hospital.service;

import com.example.hospital.dto.AvailabilityRequest;
import com.example.hospital.dto.AvailabilityResponse;
import com.example.hospital.dto.SlotResponse;
import com.example.hospital.entity.Appointment;
import com.example.hospital.entity.Doctor;
import com.example.hospital.entity.DoctorAvailability;
import com.example.hospital.exception.BusinessRuleException;
import com.example.hospital.exception.ConflictException;
import com.example.hospital.exception.ResourceNotFoundException;
import com.example.hospital.repository.AppointmentRepository;
import com.example.hospital.repository.DoctorAvailabilityRepository;
import com.example.hospital.repository.DoctorRepository;
import com.example.hospital.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class AvailabilityService {

    private final DoctorRepository doctorRepository;
    private final DoctorAvailabilityRepository availabilityRepository;
    private final AppointmentRepository appointmentRepository;

    public AvailabilityService(DoctorRepository doctorRepository,
                               DoctorAvailabilityRepository availabilityRepository,
                               AppointmentRepository appointmentRepository) {
        this.doctorRepository = doctorRepository;
        this.availabilityRepository = availabilityRepository;
        this.appointmentRepository = appointmentRepository;
    }

    /** Doctor adds a weekly working window. The doctor row is locked so concurrent edits cannot overlap. */
    public AvailabilityResponse add(AvailabilityRequest request) {
        Doctor doctor = doctorRepository.findByIdForUpdate(currentDoctor().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));

        if (!request.endTime().isAfter(request.startTime())) {
            throw new BusinessRuleException("End time must be after start time");
        }
        long minutes = Duration.between(request.startTime(), request.endTime()).toMinutes();
        if (minutes < doctor.getSlotDurationMinutes()) {
            throw new BusinessRuleException("Window is shorter than the slot duration ("
                    + doctor.getSlotDurationMinutes() + " minutes)");
        }
        if (availabilityRepository.existsOverlap(doctor.getId(), request.dayOfWeek(),
                request.startTime(), request.endTime())) {
            throw new ConflictException("This window overlaps an existing availability on " + request.dayOfWeek());
        }
        DoctorAvailability saved = availabilityRepository.save(new DoctorAvailability(
                doctor, request.dayOfWeek(), request.startTime(), request.endTime()));
        return AvailabilityResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AvailabilityResponse> list(Long doctorId) {
        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor", doctorId);
        }
        return availabilityRepository.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId).stream()
                .map(AvailabilityResponse::from)
                .toList();
    }

    public void remove(Long availabilityId) {
        Doctor me = doctorRepository.findByIdForUpdate(currentDoctor().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        DoctorAvailability window = availabilityRepository.findById(availabilityId)
                .orElseThrow(() -> new ResourceNotFoundException("Availability", availabilityId));
        if (!window.getDoctor().getId().equals(me.getId())) {
            throw new AccessDeniedException("Not your availability window");
        }

        List<Appointment> upcoming = appointmentRepository.findFutureActive(me.getId(), LocalDate.now());
        boolean hasBooking = upcoming.stream().anyMatch(a ->
                a.getAppointmentDate().getDayOfWeek() == window.getDayOfWeek()
                        && !a.getStartTime().isBefore(window.getStartTime())
                        && !a.getEndTime().isAfter(window.getEndTime()));
        if (hasBooking) {
            throw new BusinessRuleException("Cannot remove this window: upcoming appointments exist inside it");
        }
        availabilityRepository.delete(window);
    }

    /** Slots for one date: the doctor's windows cut into slot-sized pieces, minus booked/past ones. */
    @Transactional(readOnly = true)
    public List<SlotResponse> slots(Long doctorId, LocalDate date) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .filter(Doctor::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", doctorId));

        List<DoctorAvailability> windows =
                availabilityRepository.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(doctorId, date.getDayOfWeek());
        Set<LocalTime> booked = new HashSet<>(appointmentRepository.findBookedStartTimes(doctorId, date));
        LocalDateTime now = LocalDateTime.now();
        int slot = doctor.getSlotDurationMinutes();

        List<SlotResponse> result = new ArrayList<>();
        for (DoctorAvailability w : windows) {
            LocalTime start = w.getStartTime();
            while (true) {
                LocalTime end = start.plusMinutes(slot);
                if (!end.isAfter(start) || end.isAfter(w.getEndTime())) {
                    break;
                }
                boolean available = !booked.contains(start) && date.atTime(start).isAfter(now);
                result.add(new SlotResponse(start, end, available));
                start = end;
            }
        }
        return result;
    }

    private Doctor currentDoctor() {
        return doctorRepository.findByUserId(CurrentUser.get().getId())
                .orElseThrow(() -> new BusinessRuleException("No doctor profile exists for the current user"));
    }
}
