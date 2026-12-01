package com.example.hospital.service;

import com.example.hospital.dto.AuthResponse;
import com.example.hospital.dto.LoginRequest;
import com.example.hospital.dto.RegisterPatientRequest;
import com.example.hospital.entity.Patient;
import com.example.hospital.entity.Role;
import com.example.hospital.entity.User;
import com.example.hospital.exception.ConflictException;
import com.example.hospital.repository.PatientRepository;
import com.example.hospital.repository.UserRepository;
import com.example.hospital.security.AppUserDetails;
import com.example.hospital.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PatientRepository patientRepository,
                       PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse registerPatient(RegisterPatientRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account already exists for email: " + email);
        }

        User user = userRepository.save(new User(email, passwordEncoder.encode(request.password()), Role.PATIENT));

        Patient patient = new Patient();
        patient.setUser(user);
        patient.setFirstName(request.firstName().trim());
        patient.setLastName(request.lastName().trim());
        patient.setPhone(request.phone());
        patient.setDateOfBirth(request.dateOfBirth());
        patientRepository.save(patient);

        return toResponse(new AppUserDetails(user));
    }

    public AuthResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim(), request.password()));
        return toResponse((AppUserDetails) auth.getPrincipal());
    }

    private AuthResponse toResponse(AppUserDetails user) {
        return new AuthResponse(jwtService.generateToken(user), "Bearer", jwtService.getExpirationSeconds(),
                user.getId(), user.getUsername(), user.getRole());
    }
}
