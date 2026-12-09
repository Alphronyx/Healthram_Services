/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.time.LocalDate;
import java.util.UUID;

import com.healthram.domain.patient.enums.Gender;
import com.healthram.domain.patient.enums.PatientStatus;

/** Patient profile response returned from GET /v1/patients/me. */
public record PatientProfileResponse(
    UUID id,
    String mobileNumber,
    String fullName,
    LocalDate dateOfBirth,
    Gender gender,
    String email,
    PatientStatus status,
    String languagePreference,
    Boolean isProfileComplete,
    Boolean isWhatsappOpted) {}
