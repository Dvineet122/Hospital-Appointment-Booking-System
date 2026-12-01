package com.example.hospital.dto;

import com.example.hospital.entity.Role;

public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, Long userId, String email, Role role) {
}
