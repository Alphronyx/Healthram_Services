/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.common.validation.ValidMobileNumber;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A pharmacy that wants to join, entered by operations. Creates the pharmacy ({@code applied}) and
 * its owner's staff account; the owner receives an invitation to sign in and complete onboarding
 * (screens 8.1–8.3).
 *
 * @param pharmacyName the store name
 * @param addressLine the street address
 * @param city the city
 * @param state the state
 * @param pincode a served 6-digit PIN code
 * @param ownerName the owner's full name
 * @param ownerEmail the owner's e-mail address; their sign-in
 * @param ownerMobileNumber the owner's 10-digit mobile number
 * @param ownerLanguage the owner's preferred language, {@code en} if not given
 */
public record PharmacyApplicationRequest(
    @Schema(example = "Puri Health Store") @NotBlank @Size(max = 120) String pharmacyName,
    @Schema(example = "Grand Road") @NotBlank @Size(max = 200) String addressLine,
    @Schema(example = "Bhubaneswar") @NotBlank @Size(max = 80) String city,
    @Schema(example = "Odisha") @NotBlank @Size(max = 80) String state,
    @Schema(example = "751024") @NotBlank @Pattern(regexp = "[1-9][0-9]{5}") String pincode,
    @Schema(example = "Sasmita Rout") @NotBlank @Size(max = 120) String ownerName,
    @Schema(example = "sasmita@purihealth.in") @NotBlank @Email @Size(max = 254) String ownerEmail,
    @Schema(example = "9437500001") @NotBlank @ValidMobileNumber String ownerMobileNumber,
    @Schema(example = "or") @Pattern(regexp = "[a-z]{2}") String ownerLanguage) {

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "PharmacyApplicationRequest[pincode=" + pincode + "]";
  }
}
