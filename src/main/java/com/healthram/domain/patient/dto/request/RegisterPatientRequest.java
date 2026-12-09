/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import com.healthram.domain.patient.enums.Gender;

import io.swagger.v3.oas.annotations.media.Schema;

/** Step 1-of-5 profile creation – personal details (screen 1.7). */
@Schema(description = "Patient registration request – personal details")
public record RegisterPatientRequest(
    @NotBlank(message = "Full name is required") @Size(max = 200) String fullName,
    @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth,
    @NotNull(message = "Gender is required") Gender gender,
    @Schema(description = "Optional email address for invoices") @Size(max = 200) String email,
    @Schema(description = "Preferred language: en, hi, od", example = "en")
        @NotBlank
        @Size(max = 10)
        String languagePreference) {}
