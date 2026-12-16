/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import com.healthram.domain.patient.enums.FoodTiming;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One medicine on screen 1.11: either picked from the suggestions ({@code medicineId}) or typed
 * ({@code name}), with when it is taken and how much.
 *
 * @param medicineId the medicine from {@code GET /v1/medicines}; or
 * @param name the name as typed, 2 to 120 characters, when it is not in the list
 * @param morning taken in the morning
 * @param afternoon taken in the afternoon
 * @param night taken at night
 * @param foodTiming before food, after food or not sure; {@code null} if not answered
 * @param doseQuantity how much each time, in the medicine's unit: 1 tablet, 0.5 for half; {@code
 *     null} means 1
 */
@Schema(description = "A medicine from the catalogue, or a typed name, with when and how much")
public record CurrentMedicineRequest(
    @Schema(example = "9a000000-0000-4000-8000-000000000001") UUID medicineId,
    @Schema(example = "Thyronorm 50") @Size(max = 120) String name,
    @Schema(example = "true") boolean morning,
    @Schema(example = "false") boolean afternoon,
    @Schema(example = "true") boolean night,
    @Schema(example = "AFTER_FOOD") FoodTiming foodTiming,
    @Schema(example = "1", defaultValue = "1")
        @DecimalMin("0.25")
        @DecimalMax("50")
        @Digits(integer = 2, fraction = 2)
        BigDecimal doseQuantity) {

  private static final Pattern SPACES = Pattern.compile("\\s+");

  /**
   * Checks that the medicine is one or the other, never both or neither.
   *
   * @return {@code true} if valid
   */
  @Schema(hidden = true)
  @AssertTrue(message = "give medicineId, or a name of 2 to 120 characters")
  public boolean isOneKind() {
    if (medicineId != null) {
      return name == null;
    }
    var typed = typedName();
    return typed != null && typed.length() >= 2;
  }

  /**
   * Returns the typed name without extra spaces, or {@code null} for a catalogue medicine.
   *
   * @return the name, or {@code null}
   */
  public String typedName() {
    return name == null ? null : SPACES.matcher(name.strip()).replaceAll(" ");
  }

  /**
   * Returns the amount each time; 1 when not given.
   *
   * @return the amount
   */
  public BigDecimal quantity() {
    return doseQuantity == null ? BigDecimal.ONE : doseQuantity;
  }

  /** Returns a description without the typed name or the dose, which are health data. */
  @Override
  public String toString() {
    return "CurrentMedicineRequest[medicineId=" + medicineId + "]";
  }
}
