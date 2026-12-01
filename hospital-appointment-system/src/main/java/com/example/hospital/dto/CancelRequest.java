package com.example.hospital.dto;

import jakarta.validation.constraints.Size;

public record CancelRequest(
        @Size(max = 255, message = "Reason must not exceed 255 characters")
        String reason
) {
}
