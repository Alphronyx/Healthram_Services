/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.common.validation.PlausibleDateOfBirth;
import com.healthram.domain.patient.enums.Gender;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * "About you" (screens 1.7 and 6.4): the person who receives care.
 *
 * @param fullName the full name, as on prescriptions
 * @param dateOfBirth the date of birth; decides whether a guardian must consent
 * @param gender female, male, other or not stated
 * @param email an e-mail address for invoices; optional
 * @param languageCode the preferred language ({@code en}, {@code hi}, {@code or}); the account's
 *     language if not given
 */
public record PersonalDetailsRequest(
    @Schema(example = "Kamala Iyer") @NotBlank @Size(max = 120) String fullName,
    @Schema(example = "1958-03-14") @NotNull @PlausibleDateOfBirth LocalDate dateOfBirth,
    @Schema(example = "FEMALE") @NotNull Gender gender,
    @Schema(example = "kamala@example.com") @Email @Size(max = 254) String email,
    @Schema(example = "or") @Pattern(regexp = "[a-z]{2}") String languageCode) {

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "PersonalDetailsRequest[gender=" + gender + "]";
  }
}
