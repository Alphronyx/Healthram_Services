/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.domain.patient.enums.Gender;
import com.healthram.domain.patient.enums.TextSize;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Changes to a patient's details (screens 5.1, 5.2 and 6.21, BR-ENR-006). Only the fields sent
 * change. The date of birth is not changed here: it decides who consents for the patient, so a
 * correction goes through support ("Correct my data", screen 5.5).
 *
 * @param fullName the full name
 * @param gender the gender
 * @param email the e-mail address for invoices; an empty string removes it
 * @param languageCode the preferred language (5.2); for the account holder's own profile the app,
 *     SMS and WhatsApp messages follow it
 * @param textSize the text size in the apps and on labels (5.2)
 * @param highContrast stronger colours and borders (5.2)
 * @param screenReaderLabels extra labels for TalkBack and VoiceOver (5.2)
 */
public record UpdateProfileRequest(
    @Schema(example = "Kamala Iyer") @Pattern(regexp = ".*\\S.*") @Size(max = 120) String fullName,
    @Schema(example = "FEMALE") Gender gender,
    @Schema(example = "kamala@example.com") @Email @Size(max = 254) String email,
    @Schema(example = "hi") @Pattern(regexp = "[a-z]{2}") String languageCode,
    @Schema(example = "LARGE") TextSize textSize,
    @Schema(example = "false") Boolean highContrast,
    @Schema(example = "true") Boolean screenReaderLabels) {

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "UpdateProfileRequest[gender=" + gender + ", languageCode=" + languageCode + "]";
  }
}
