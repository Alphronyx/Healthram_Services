/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

import com.healthram.domain.reference.enums.AllergenCategory;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One allergy chip on screen 1.10: either a suggestion picked from the list ({@code allergenId}),
 * or text the patient typed on a tab ({@code category} and {@code freeText}).
 *
 * @param allergenId the allergen from {@code GET /v1/allergens}; alone
 * @param category the tab the text was typed on; with {@code freeText}
 * @param freeText the typed text, up to 100 characters; with {@code category}
 */
@Schema(description = "An allergen from the list, or text typed on a tab")
public record AllergyRequest(
    @Schema(example = "a0000000-0000-4000-8000-000000000001") UUID allergenId,
    @Schema(example = "OTHER") AllergenCategory category,
    @Schema(example = "Perfume") @Size(max = 100) String freeText) {

  /**
   * Checks that the chip is one or the other, never both or neither.
   *
   * @return {@code true} if valid
   */
  @Schema(hidden = true)
  @AssertTrue(message = "give allergenId alone, or category with freeText")
  public boolean isOneKind() {
    return allergenId != null
        ? category == null && freeText == null
        : category != null && freeText != null && !freeText.isBlank();
  }

  /**
   * Reports whether the patient typed this one.
   *
   * @return {@code true} for typed text
   */
  public boolean isTyped() {
    return allergenId == null;
  }

  /** Returns a description without the typed text, which is health data. */
  @Override
  public String toString() {
    return "AllergyRequest[allergenId=" + allergenId + ", category=" + category + "]";
  }
}
