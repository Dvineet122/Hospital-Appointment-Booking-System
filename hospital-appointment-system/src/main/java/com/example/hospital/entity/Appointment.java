package com.example.hospital.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Double-booking protection, layer 2 (the database itself):
 * activeFlag is 1 while the appointment occupies its slot and NULL once it is cancelled.
 * The unique key (doctor, date, start time, active flag) therefore allows only ONE active
 * appointment per doctor slot, while any number of cancelled rows (NULL) may coexist,
 * because MySQL treats NULLs as distinct in unique indexes.
 */
@Entity
@Table(name = "appointments",
        uniqueConstraints = @UniqueConstraint(name = "uk_active_doctor_slot",
                columnNames = {"doctor_id", "appointment_date", "start_time", "active_flag"}),
        indexes = {
                @Index(name = "idx_appt_doctor_date", columnList = "doctor_id, appointment_date"),
                @Index(name = "idx_appt_patient_date", columnList = "patient_id, appointment_date")
        })
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @Column(name = "appointment_date", nullable = false)
    private LocalDate appointmentDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    @Column(length = 255)
    private String reason;

    @Column(name = "active_flag")
    private Integer activeFlag = 1;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancelled_by", length = 10)
    private Role cancelledBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Version
    private Long version;

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Appointment() {
    }

    public Appointment(Doctor doctor, Patient patient, LocalDate date, LocalTime start, LocalTime end, String reason) {
        this.doctor = doctor;
        this.patient = patient;
        this.appointmentDate = date;
        this.startTime = start;
        this.endTime = end;
        this.reason = reason;
    }

    public void cancel(Role by, String reason) {
        this.status = AppointmentStatus.CANCELLED;
        this.activeFlag = null; // frees the slot in the unique key
        this.cancelledAt = LocalDateTime.now();
        this.cancelledBy = by;
        this.cancelReason = reason;
    }

    public void complete() {
        this.status = AppointmentStatus.COMPLETED;
    }

    public LocalDateTime startDateTime() {
        return appointmentDate.atTime(startTime);
    }

    public Long getId() { return id; }
    public Doctor getDoctor() { return doctor; }
    public Patient getPatient() { return patient; }
    public LocalDate getAppointmentDate() { return appointmentDate; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public AppointmentStatus getStatus() { return status; }
    public String getReason() { return reason; }
    public Integer getActiveFlag() { return activeFlag; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public String getCancelReason() { return cancelReason; }
    public Role getCancelledBy() { return cancelledBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
