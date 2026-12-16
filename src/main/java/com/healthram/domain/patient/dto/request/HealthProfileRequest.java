/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.healthram.domain.patient.enums.AllergyAnswer;
import com.healthram.domain.patient.enums.PregnancyAnswer;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Everything on screen 1.10, saved in one call on "Next: your medicines". It replaces the earlier
 * answers that nobody has checked yet.
 *
 * @param hasAllergies yes, no or unsure
 * @param allergies the chips; only with {@code YES}
 * @param conditions the conditions as typed, up to 500 characters; empty or {@code null} for none
 * @param pregnancy the answer, only for women aged 18 and over; {@code null} keeps the earlier one
 */
@Schema(description = "The answers on screen 1.10")
public record HealthProfileRequest(
    @Schema(example = "YES") @NotNull AllergyAnswer hasAllergies,
    @Size(max = 30) List<@Valid @NotNull AllergyRequest> allergies,
    @Schema(example = "Diabetes, high blood pressure") @Size(max = 500) String conditions,
    @Schema(example = "NO") PregnancyAnswer pregnancy) {

  /** Makes a missing list an empty one. */
  public HealthProfileRequest {
    allergies = allergies == null ? List.of() : List.copyOf(allergies);
  }

  /**
   * Checks that allergies are listed only after answering yes.
   *
   * @return {@code true} if valid
   */
  @Schema(hidden = true)
  @AssertTrue(message = "allergies are listed only when hasAllergies is YES")
  public boolean isAllergiesConsistent() {
    return hasAllergies == AllergyAnswer.YES || allergies.isEmpty();
  }

  /**
   * Returns the conditions without surrounding spaces, or {@code null} for none.
   *
   * @return the text, or {@code null}
   */
  public String conditionsText() {
    return conditions == null || conditions.isBlank() ? null : conditions.strip();
  }

  /** Returns a description without health data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "HealthProfileRequest[allergies=" + allergies.size() + "]";
  }
}
