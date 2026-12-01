package com.example.hospital.dto;

import java.time.LocalTime;

public record SlotResponse(LocalTime startTime, LocalTime endTime, boolean available) {
}
