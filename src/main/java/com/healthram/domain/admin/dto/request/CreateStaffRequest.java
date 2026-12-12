/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.admin.dto.request;

import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.common.security.Role;
import com.healthram.common.validation.ValidMobileNumber;
import com.healthram.domain.pharmacy.dto.request.PharmacistRegistrationRequest;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A HealthRam staff member to create (admin console, users). They receive an invitation by e-mail
 * to set their password and authenticator.
 *
 * @param fullName the person's full name
 * @param email their work e-mail address; their sign-in
 * @param mobileNumber their 10-digit mobile number, optional
 * @param language their preferred language, {@code en} if not given
 * @param roles one or more of {@code PHARMACIST}, {@code SUPPORT}, {@code OPS}, {@code FINANCE},
 *     {@code COMPLIANCE}
 * @param registration required with {@code PHARMACIST}: council registration
 */
public record CreateStaffRequest(
    @Schema(example = "Rina Das") @NotBlank @Size(max = 120) String fullName,
    @Schema(example = "rina.das@healthram.in") @NotBlank @Email @Size(max = 254) String email,
    @Schema(example = "9437300001") @ValidMobileNumber String mobileNumber,
    @Schema(example = "en") @Pattern(regexp = "[a-z]{2}") String language,
    @NotEmpty @Size(max = 5) Set<@NotNull Role> roles,
    @Valid PharmacistRegistrationRequest registration) {

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "CreateStaffRequest[roles=" + roles + "]";
  }
}
