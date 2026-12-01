package com.example.hospital.repository;

import com.example.hospital.entity.Appointment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>, JpaSpecificationExecutor<Appointment> {

    @Override
    @EntityGraph(attributePaths = {"doctor", "patient"})
    Page<Appointment> findAll(Specification<Appointment> spec, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Long id);

    /** Active = occupies its slot (booked or completed, not cancelled). */
    @Query("SELECT COUNT(a) > 0 FROM Appointment a WHERE a.doctor.id = :doctorId "
            + "AND a.appointmentDate = :date AND a.activeFlag = 1 "
            + "AND a.startTime < :end AND a.endTime > :start")
    boolean existsDoctorOverlap(@Param("doctorId") Long doctorId, @Param("date") LocalDate date,
                                @Param("start") LocalTime start, @Param("end") LocalTime end);

    @Query("SELECT COUNT(a) > 0 FROM Appointment a WHERE a.patient.id = :patientId "
            + "AND a.appointmentDate = :date AND a.activeFlag = 1 "
            + "AND a.startTime < :end AND a.endTime > :start")
    boolean existsPatientOverlap(@Param("patientId") Long patientId, @Param("date") LocalDate date,
                                 @Param("start") LocalTime start, @Param("end") LocalTime end);

    @Query("SELECT a.startTime FROM Appointment a WHERE a.doctor.id = :doctorId "
            + "AND a.appointmentDate = :date AND a.activeFlag = 1")
    List<LocalTime> findBookedStartTimes(@Param("doctorId") Long doctorId, @Param("date") LocalDate date);

    @Query("SELECT a FROM Appointment a WHERE a.doctor.id = :doctorId "
            + "AND a.activeFlag = 1 AND a.appointmentDate >= :today")
    List<Appointment> findFutureActive(@Param("doctorId") Long doctorId, @Param("today") LocalDate today);

    @Query("SELECT COUNT(a) > 0 FROM Appointment a WHERE a.doctor.id = :doctorId "
            + "AND a.activeFlag = 1 AND a.appointmentDate >= :today")
    boolean existsFutureActive(@Param("doctorId") Long doctorId, @Param("today") LocalDate today);
}
