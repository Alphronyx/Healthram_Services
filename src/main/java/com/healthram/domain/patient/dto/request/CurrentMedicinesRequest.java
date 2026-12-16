/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Screen 1.11 saved in one call on "Submit". It replaces the earlier medicines that nobody has
 * checked yet; medicines a pharmacist has checked stay.
 *
 * @param takesMedicines the answer to "Do you take any medicines regularly?"
 * @param medicines the medicines; only with {@code true}
 */
@Schema(description = "The answers on screen 1.11")
public record CurrentMedicinesRequest(
    @Schema(example = "true") @NotNull Boolean takesMedicines,
    @Size(max = 30) List<@Valid @NotNull CurrentMedicineRequest> medicines) {

  /** Makes a missing list an empty one. */
  public CurrentMedicinesRequest {
    medicines = medicines == null ? List.of() : List.copyOf(medicines);
  }

  /**
   * Checks that medicines are listed only after answering yes.
   *
   * @return {@code true} if valid
   */
  @Schema(hidden = true)
  @AssertTrue(message = "medicines are listed only when takesMedicines is true")
  public boolean isMedicinesConsistent() {
    return Boolean.TRUE.equals(takesMedicines) || medicines.isEmpty();
  }

  /** Returns a description without health data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "CurrentMedicinesRequest[medicines=" + medicines.size() + "]";
  }
}
