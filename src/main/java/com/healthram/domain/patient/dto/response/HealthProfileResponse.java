/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.patient.enums.AllergyAnswer;
import com.healthram.domain.patient.enums.PregnancyAnswer;
import com.healthram.domain.patient.enums.VerificationStatus;
import com.healthram.domain.reference.enums.AllergenKind;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A patient's answers on screen 1.10, as the app shows them again.
 *
 * @param answered whether the allergy question has ever been answered; {@code false} after a skip
 * @param hasAllergies the last answer, or {@code null} if never answered
 * @param allergies the current allergies, checked or not; ruled-out ones are left out
 * @param conditions the current conditions, checked or not; ruled-out ones are left out
 * @param pregnancyAsked whether to show the pregnancy question: women aged 18 and over
 * @param pregnancy the current answer, or {@code null}
 * @param canEdit whether the signed-in login may save answers for this patient
 */
@Schema(description = "A patient's allergies, conditions and pregnancy answer")
public record HealthProfileResponse(
    boolean answered,
    @Schema(example = "YES") AllergyAnswer hasAllergies,
    List<AllergyItem> allergies,
    List<ConditionItem> conditions,
    boolean pregnancyAsked,
    @Schema(example = "NO") PregnancyAnswer pregnancy,
    boolean canEdit) {

  /**
   * One allergy.
   *
   * @param id the allergy
   * @param allergenId the allergen from the list, or {@code null} for typed text
   * @param name the allergen's name, or the typed text
   * @param kind what it is
   * @param verification checked by a pharmacist or not; a checked one cannot be removed by the
   *     patient's side
   */
  @Schema(name = "HealthProfileAllergy", description = "One allergy")
  public record AllergyItem(
      UUID id,
      @Schema(example = "a0000000-0000-4000-8000-000000000001") UUID allergenId,
      @Schema(example = "Penicillins") String name,
      @Schema(example = "DRUG_CLASS") AllergenKind kind,
      @Schema(example = "PATIENT_REPORTED") VerificationStatus verification) {}

  /**
   * One condition.
   *
   * @param id the condition
   * @param description as typed, or as the pharmacist recorded it
   * @param icd10Code the pharmacist's ICD-10 code, or {@code null} until coded
   * @param verification checked by a pharmacist or not
   */
  @Schema(name = "HealthProfileCondition", description = "One condition")
  public record ConditionItem(
      UUID id,
      @Schema(example = "Diabetes, high blood pressure") String description,
      @Schema(example = "E11.9") String icd10Code,
      @Schema(example = "PATIENT_REPORTED") VerificationStatus verification) {}
}
