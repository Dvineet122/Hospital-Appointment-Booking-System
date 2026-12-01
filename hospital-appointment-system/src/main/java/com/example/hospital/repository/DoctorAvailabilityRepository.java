package com.example.hospital.repository;

import com.example.hospital.entity.DoctorAvailability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

public interface DoctorAvailabilityRepository extends JpaRepository<DoctorAvailability, Long> {

    List<DoctorAvailability> findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(Long doctorId);

    List<DoctorAvailability> findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(Long doctorId, DayOfWeek dayOfWeek);

    @Query("SELECT COUNT(a) > 0 FROM DoctorAvailability a WHERE a.doctor.id = :doctorId "
            + "AND a.dayOfWeek = :day AND a.startTime < :end AND a.endTime > :start")
    boolean existsOverlap(@Param("doctorId") Long doctorId, @Param("day") DayOfWeek day,
                          @Param("start") LocalTime start, @Param("end") LocalTime end);
}
