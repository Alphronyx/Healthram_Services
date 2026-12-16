/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.healthram.domain.patient.enums.FoodTiming;
import com.healthram.domain.patient.enums.MedicineSource;
import com.healthram.domain.patient.enums.VerificationStatus;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A patient's answers on screen 1.11, as the app shows them again.
 *
 * @param answered whether the question has ever been answered; {@code false} after a skip
 * @param takesMedicines the last answer, or {@code null} if never answered
 * @param medicines the current medicines, checked or not; ruled-out ones, and ones a verified
 *     prescription has replaced, are left out
 * @param canEdit whether the signed-in login may save answers for this patient
 */
@Schema(description = "A patient's current medicines, as reported")
public record CurrentMedicinesResponse(
    boolean answered, Boolean takesMedicines, List<MedicineItem> medicines, boolean canEdit) {

  /** Makes the list immutable. */
  public CurrentMedicinesResponse {
    medicines = List.copyOf(medicines);
  }

  /**
   * One medicine.
   *
   * @param id the reported medicine
   * @param medicineId the catalogue medicine, or {@code null} for a typed name
   * @param name the catalogue name, or the name as typed
   * @param strength for example "500 mg"; {@code null} for a typed name
   * @param dosageForm for example "Tablet", the unit of {@code doseQuantity}; {@code null} for a
   *     typed name
   * @param morning taken in the morning
   * @param afternoon taken in the afternoon
   * @param night taken at night
   * @param pattern morning-afternoon-night, for example {@code 1-0-1}
   * @param foodTiming before or after food, or {@code null} if not answered
   * @param doseQuantity how much each time
   * @param verification checked by a pharmacist or not; a checked one cannot be changed or removed
   *     by the patient's side
   * @param source how it was added
   * @param addedByYou whether the signed-in login added it: "added by you · not checked yet"
   */
  @Schema(name = "CurrentMedicine", description = "One reported medicine")
  public record MedicineItem(
      UUID id,
      @Schema(example = "9a000000-0000-4000-8000-000000000001") UUID medicineId,
      @Schema(example = "Glycomet 500 mg tablet") String name,
      @Schema(example = "500 mg") String strength,
      @Schema(example = "Tablet") String dosageForm,
      boolean morning,
      boolean afternoon,
      boolean night,
      @Schema(example = "1-0-1") String pattern,
      @Schema(example = "AFTER_FOOD") FoodTiming foodTiming,
      @Schema(example = "1") BigDecimal doseQuantity,
      @Schema(example = "PATIENT_REPORTED") VerificationStatus verification,
      @Schema(example = "TYPED") MedicineSource source,
      boolean addedByYou) {}
}
