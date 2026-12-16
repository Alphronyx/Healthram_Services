/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.dto.response;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One medicine from the catalogue, as a search suggestion or on a patient's list.
 *
 * @param id the medicine; send it back to add the medicine
 * @param name the full name to show, for example "Glycomet 500 mg tablet"
 * @param brandName the brand, for example "Glycomet 500"
 * @param manufacturer who makes it
 * @param dosageForm the form's code, for example {@code tablet}
 * @param dosageFormName the form to show, for example "Tablet"
 * @param strength for example "500 mg"
 * @param ingredients the generic names, for example "Metformin"
 * @param prescriptionRequired whether it needs a prescription (any schedule but OTC)
 */
@Schema(description = "A medicine from the catalogue")
public record MedicineResponse(
    UUID id,
    @Schema(example = "Glycomet 500 mg tablet") String name,
    @Schema(example = "Glycomet 500") String brandName,
    @Schema(example = "USV") String manufacturer,
    @Schema(example = "tablet") String dosageForm,
    @Schema(example = "Tablet") String dosageFormName,
    @Schema(example = "500 mg") String strength,
    @Schema(example = "[\"Metformin\"]") List<String> ingredients,
    boolean prescriptionRequired) {

  /** Makes the ingredients immutable. */
  public MedicineResponse {
    ingredients = List.copyOf(ingredients);
  }
}
