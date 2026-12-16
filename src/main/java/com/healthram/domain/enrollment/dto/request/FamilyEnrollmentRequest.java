/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.enrollment.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.common.validation.ValidMobileNumber;
import com.healthram.domain.consent.dto.request.ConsentChoicesRequest;
import com.healthram.domain.enrollment.enums.SignUpChannel;
import com.healthram.domain.patient.dto.request.AddressRequest;
import com.healthram.domain.patient.dto.request.CurrentMedicinesRequest;
import com.healthram.domain.patient.dto.request.GuardianRequest;
import com.healthram.domain.patient.dto.request.HealthProfileRequest;
import com.healthram.domain.patient.dto.request.PersonalDetailsRequest;
import com.healthram.domain.patient.enums.Relationship;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A family member's profile (1.7 "A family member", 1.16, 1.8, 1.12). The family member, or for
 * someone under 18 their guardian, has received an OTP from {@code POST /v1/enrollment/family/otp};
 * it proves they agree.
 *
 * @param relationship how the account holder is related to the family member, for example {@code
 *     SON} when adding a mother; not {@code SELF}
 * @param person about the family member
 * @param mobileNumber the family member's own 10-digit mobile number; required from 18, optional
 *     for a child
 * @param guardian the parent or guardian, for someone under 18 only
 * @param otp the OTP the family member (or guardian) received
 * @param address the delivery address
 * @param healthProfile the family member's allergies, conditions and pregnancy (1.10); {@code null}
 *     if skipped
 * @param currentMedicines the family member's current medicines (1.11); {@code null} if skipped
 * @param consents the family member's consent choices
 * @param channel app or website; {@code APP} if not given
 * @param accountHolderName the name of the person adding the family member, when they have no
 *     profile of their own; shown on 1.15 "Welcome back" and to the family member. Ignored for an
 *     account that has its own profile, whose name comes from it
 */
public record FamilyEnrollmentRequest(
    @Schema(example = "SON") @NotNull Relationship relationship,
    @Valid @NotNull PersonalDetailsRequest person,
    @Schema(example = "9437000088") @ValidMobileNumber String mobileNumber,
    @Valid GuardianRequest guardian,
    @Schema(example = "307151") @NotBlank @Pattern(regexp = "\\d{6}") String otp,
    @Valid @NotNull AddressRequest address,
    @Schema(
            description =
                "Screen 1.10, allergies, conditions and pregnancy. Leave out if the patient tapped"
                    + " Skip")
        @Valid
        HealthProfileRequest healthProfile,
    @Schema(description = "Screen 1.11, current medicines. Leave out if the patient tapped Skip")
        @Valid
        CurrentMedicinesRequest currentMedicines,
    @Valid @NotNull ConsentChoicesRequest consents,
    @Schema(example = "APP") SignUpChannel channel,
    @Schema(example = "Ravi Iyer") @Pattern(regexp = ".*\\S.*") @Size(max = 120)
        String accountHolderName) {

  /** Returns a description without personal data or the OTP, so neither leaks into logs. */
  @Override
  public String toString() {
    return "FamilyEnrollmentRequest[relationship=" + relationship + ", " + address + "]";
  }
}
