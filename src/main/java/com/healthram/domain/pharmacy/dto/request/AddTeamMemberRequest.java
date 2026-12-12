/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.common.validation.ValidMobileNumber;
import com.healthram.domain.pharmacy.enums.StaffPosition;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A person a pharmacy owner adds to their team. They receive an invitation to set their password
 * and authenticator.
 *
 * @param position {@code PHARMACIST} or {@code COUNTER}
 * @param fullName the person's full name
 * @param email their e-mail address; their sign-in
 * @param mobileNumber their 10-digit mobile number
 * @param language their preferred language, {@code en} if not given
 * @param registration required for a pharmacist: council registration
 */
public record AddTeamMemberRequest(
    @NotNull StaffPosition position,
    @Schema(example = "Amit Jena") @NotBlank @Size(max = 120) String fullName,
    @Schema(example = "amit@jagannathmedical.in") @NotBlank @Email @Size(max = 254) String email,
    @Schema(example = "9437100009") @NotBlank @ValidMobileNumber String mobileNumber,
    @Schema(example = "or") @Pattern(regexp = "[a-z]{2}") String language,
    @Valid PharmacistRegistrationRequest registration) {

  /**
   * The owner position is set only when operations creates the pharmacy.
   *
   * @return {@code true} unless the position is the owner
   */
  @AssertTrue(message = "position must be PHARMACIST or COUNTER")
  @Schema(hidden = true)
  public boolean isPositionAllowed() {
    return position == null || position.isManagedByOwner();
  }

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "AddTeamMemberRequest[position=" + position + "]";
  }
}
