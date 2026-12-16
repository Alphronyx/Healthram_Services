/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Opens, closes or changes delivery to a PIN code (admin console). Opening a PIN code sends the
 * "delivery has started" SMS to every patient there who asked for it on screen 1.9.
 *
 * @param city the city
 * @param state the state
 * @param serviceable whether we deliver there
 * @param expressAvailable whether express delivery runs there; only where we deliver
 * @param coldChainAvailable whether cold-chain items can go there; only where we deliver
 */
public record ServiceAreaUpdateRequest(
    @Schema(example = "Bhubaneswar") @NotBlank @Size(max = 80) String city,
    @Schema(example = "Odisha") @NotBlank @Size(max = 80) String state,
    @Schema(example = "true") boolean serviceable,
    @Schema(example = "false") boolean expressAvailable,
    @Schema(example = "false") boolean coldChainAvailable) {

  /**
   * Express and cold-chain delivery exist only where we deliver at all.
   *
   * @return {@code true} if consistent
   */
  @Schema(hidden = true)
  @AssertTrue(message = "express and cold chain need serviceable")
  public boolean isConsistent() {
    return serviceable || (!expressAvailable && !coldChainAvailable);
  }
}
